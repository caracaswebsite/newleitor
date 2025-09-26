package com.zebra.rfid.demo.sdksample;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Gerenciador de sincronização RFID com sistema de fila e contadores
 */
public class RFIDSyncManager {
    private static final String TAG = "RFIDSyncManager";
    private static final String PREFS_NAME = "RFIDSyncCounters";
    private static final String KEY_TOTAL_READS = "total_reads";
    private static final String KEY_TOTAL_SENT = "total_sent";
    private static final String KEY_SENT_KEYS = "sent_keys";

    private static RFIDSyncManager instance;
    private Context context;
    private ConcurrentLinkedQueue<PendingRFID> pendingQueue;
    private Handler retryHandler;
    private boolean isRetrying = false;

    // Modo leitura única (evita duplicados em janela de tempo)
    private static boolean uniqueModeEnabled = true;
    private static long uniqueWindowMs = 3000; // 3s
    private java.util.HashMap<String, Long> lastSeen = new java.util.HashMap<>();

    // Chaves já enviadas (para evitar reenvio do mesmo evento)
    private java.util.LinkedHashSet<String> sentKeys = new java.util.LinkedHashSet<>();
    private static final int MAX_SENT_KEYS = 500;

    // Contadores
    private int totalReads = 0;
    private int totalSent = 0;
    
    // Listeners
    private SyncStatusListener statusListener;
    
    public interface SyncStatusListener {
        void onCountersUpdated(int totalReads, int pendingCount, int totalSent);
        void onSyncStatusChanged(String status, boolean success);
        void onChipStatusChanged(String chipId, boolean sent, String timestamp);
    }
    
    /**
     * Classe para representar um RFID pendente
     */
    public static class PendingRFID {
        public String chipId;
        public String timestamp;
        public int retryCount;
        
        public PendingRFID(String chipId, String timestamp) {
            this.chipId = chipId;
            this.timestamp = timestamp;
            this.retryCount = 0;
        }
    }
    
    private RFIDSyncManager(Context context) {
        this.context = context.getApplicationContext();
        this.pendingQueue = new ConcurrentLinkedQueue<>();
        this.retryHandler = new Handler(Looper.getMainLooper());
        loadCounters();
        loadSentKeys();
    }
    
    public static synchronized RFIDSyncManager getInstance(Context context) {
        if (instance == null) {
            instance = new RFIDSyncManager(context);
        }
        return instance;
    }
    
    /**
     * Define o listener para callbacks de status
     */
    public void setSyncStatusListener(SyncStatusListener listener) {
        this.statusListener = listener;
    }
    
    /**
     * Adiciona um novo RFID lido (gera timestamp internamente) respeitando modo único
     */
    public void addRFIDRead(String chipId) {
        if (!allowRead(chipId)) {
            Log.d(TAG, "Ignorado por modo único: " + chipId);
            return;
        }
        // Gera timestamp e delega para a sobrecarga que usa timestamp fornecido
        SimpleDateFormat dateFormat = new SimpleDateFormat("ddMMyyyy", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        Date now = new Date();
        String timestamp = dateFormat.format(now) + "," + timeFormat.format(now);
        addRFIDRead(chipId, timestamp);
    }

    /**
     * Adiciona um novo RFID lido usando um timestamp já calculado pelo chamador (mantém UI e sync alinhados)
     */
    public void addRFIDRead(String chipId, String timestamp) {
        totalReads++;
        saveCounters();

        String formattedId = OneDriveManager.formatChipId(chipId);
        String key = makeKey(formattedId, timestamp);

        // Se este evento já foi enviado, não reenviar
        if (sentKeys.contains(key)) {
            Log.d(TAG, "Ignorando evento já enviado: " + key);
            notifyChipStatus(formattedId, true, timestamp);
            return;
        }

        if (OneDriveManager.isConfigured(context)) {
            // Enviar imediatamente
            trySync(formattedId, timestamp, false);
        } else {
            // Adicionar à fila se não configurado (sem duplicar)
            if (!isInQueue(key)) {
                pendingQueue.offer(new PendingRFID(formattedId, timestamp));
                updateCounters();
            }
            notifyStatus("OneDrive não configurado", false);
            // Feedback visual imediato
            notifyChipStatus(formattedId, false, timestamp);
        }
    }
    
    /**
     * Tenta sincronizar um RFID
     */
    private void trySync(String chipId, String timestamp, boolean isRetry) {
        String formattedChipId = OneDriveManager.formatChipId(chipId);
        String key = makeKey(formattedChipId, timestamp);

        // Se já foi enviado, não reenviar
        if (sentKeys.contains(key)) {
            Log.d(TAG, "Já enviado (skip): " + key);
            notifyChipStatus(formattedChipId, true, timestamp);
            return;
        }

        if (!isRetry) {
            Log.d(TAG, "Tentando sincronizar RFID: " + formattedChipId);
        }
        // Notificar como pendente imediatamente
        notifyChipStatus(formattedChipId, false, timestamp);

        OneDriveManager.saveRFIDData(context, formattedChipId, new OneDriveManager.OneDriveCallback() {
            @Override
            public void onSuccess(String message) {
                totalSent++;
                saveCounters();
                addSentKey(key);
                pruneQueueForKey(key);
                updateCounters();
                notifyStatus("RFID " + formattedChipId + " sincronizado!", true);
                notifyChipStatus(formattedChipId, true, timestamp);
                Log.d(TAG, "RFID sincronizado com sucesso: " + formattedChipId);
            }

            @Override
            public void onError(String error) {
                // Adicionar à fila de pendentes (evitar duplicatas)
                PendingRFID pending = new PendingRFID(formattedChipId, timestamp);
                String k = makeKey(formattedChipId, timestamp);
                if (!isInQueue(k)) {
                    pendingQueue.offer(pending);
                    updateCounters();
                }
                notifyStatus("Erro sync: " + error.substring(0, Math.min(50, error.length())), false);
                notifyChipStatus(formattedChipId, false, timestamp);
                Log.w(TAG, "Erro ao sincronizar RFID, adicionado à fila: " + formattedChipId);

                // Iniciar retry automático se não estiver rodando
                if (!isRetrying) {
                    startRetryProcess();
                }
            }
        });
    }
    
    /**
     * Inicia o processo de retry automático
     */
    private void startRetryProcess() {
        if (isRetrying) return;
        
        isRetrying = true;
        Log.d(TAG, "Iniciando processo de retry automático");
        
        retryHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                retryPendingRFIDs();
            }
        }, 30000); // Retry após 30 segundos
    }
    
    /**
     * Tenta reenviar RFIDs pendentes
     */
    public void retryPendingRFIDs() {
        if (pendingQueue.isEmpty()) {
            isRetrying = false;
            return;
        }
        
        if (!OneDriveManager.isConfigured(context)) {
            Log.w(TAG, "OneDrive não configurado para retry");
            scheduleNextRetry();
            return;
        }
        
        Log.d(TAG, "Tentando reenviar " + pendingQueue.size() + " RFIDs pendentes");
        
        List<PendingRFID> toRetry = new ArrayList<>();
        PendingRFID pending;
        
        // Pegar até 5 itens da fila para retry
        int count = 0;
        while ((pending = pendingQueue.poll()) != null && count < 5) {
            pending.retryCount++;
            // Pular itens já enviados
            if (sentKeys.contains(makeKey(pending.chipId, pending.timestamp))) {
                continue;
            }
            toRetry.add(pending);
            count++;
        }

        for (PendingRFID rfid : toRetry) {
            if (rfid.retryCount <= 3) { // Máximo 3 tentativas
                trySync(rfid.chipId, rfid.timestamp, true);
            } else {
                Log.w(TAG, "RFID " + rfid.chipId + " descartado após 3 tentativas");
            }
        }
        
        scheduleNextRetry();
    }
    
    /**
     * Agenda próximo retry
     */
    private void scheduleNextRetry() {
        if (!pendingQueue.isEmpty()) {
            retryHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    retryPendingRFIDs();
                }
            }, 60000); // Próximo retry em 1 minuto
        } else {
            isRetrying = false;
            Log.d(TAG, "Todos os RFIDs foram sincronizados");
        }
    }
    
    /**
     * Força retry manual de todos os pendentes
     */
    public void forceRetryAll() {
        Log.d(TAG, "Retry manual forçado");
        retryPendingRFIDs();
    }
    
    /**
     * Atualiza os contadores na interface
     */
    private void updateCounters() {
        if (statusListener != null) {
            statusListener.onCountersUpdated(totalReads, pendingQueue.size(), totalSent);
        }
    }
    
    /**
     * Notifica mudança de status
     */
    private void notifyStatus(String status, boolean success) {
        if (statusListener != null) {
            statusListener.onSyncStatusChanged(status, success);
        }
    }

    /**
     * Notifica mudança de status de chip individual
     */
    private void notifyChipStatus(String chipId, boolean sent, String timestamp) {
        if (statusListener != null) {
            statusListener.onChipStatusChanged(chipId, sent, timestamp);
        }
    }
    
    /**
     * Carrega contadores do SharedPreferences
     */
    private void loadCounters() {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        totalReads = prefs.getInt(KEY_TOTAL_READS, 0);
        totalSent = prefs.getInt(KEY_TOTAL_SENT, 0);
    }
    
    /**
     * Salva contadores no SharedPreferences
     */
    private void saveCounters() {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(KEY_TOTAL_READS, totalReads);
        editor.putInt(KEY_TOTAL_SENT, totalSent);
        editor.apply();
    }

    private void loadSentKeys() {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String stored = prefs.getString(KEY_SENT_KEYS, "");
        if (!stored.isEmpty()) {
            String[] parts = stored.split("\n");
            for (String s : parts) if (!s.isEmpty()) sentKeys.add(s);
        }
    }

    private void saveSentKeys() {
        while (sentKeys.size() > MAX_SENT_KEYS) {
            String first = sentKeys.iterator().next();
            sentKeys.remove(first);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        StringBuilder sb = new StringBuilder();
        for (String k : sentKeys) sb.append(k).append('\n');
        editor.putString(KEY_SENT_KEYS, sb.toString());
        editor.apply();
    }

    /**
     * Limpa todos os contadores
     */
    public void clearCounters() {
        totalReads = 0;
        totalSent = 0;
        pendingQueue.clear();
        sentKeys.clear();
        saveCounters();
        saveSentKeys();
        updateCounters();
        Log.d(TAG, "Contadores limpos");
    }

    /**
     * Obtém estatísticas
     */
    public String getStatistics() {
        return String.format("Lidas: %d | Pendentes: %d | Enviadas: %d", 
                totalReads, pendingQueue.size(), totalSent);
    }
    
    /**
     * Obtém contadores individuais
     */
    public int getTotalReads() { return totalReads; }
    public int getPendingCount() { return pendingQueue.size(); }
    public int getTotalSent() { return totalSent; }

    private String makeKey(String chipId, String timestamp) {
        return (timestamp + "," + OneDriveManager.formatChipId(chipId)).toUpperCase(java.util.Locale.ROOT);
    }

    private void addSentKey(String key) {
        sentKeys.add(key);
        saveSentKeys();
    }

    private boolean isInQueue(String key) {
        for (PendingRFID p : pendingQueue) {
            if (makeKey(p.chipId, p.timestamp).equals(key)) return true;
        }
        return false;
    }

    private void pruneQueueForKey(String key) {
        if (pendingQueue.isEmpty()) return;
        List<PendingRFID> tmp = new ArrayList<>();
        for (PendingRFID p : pendingQueue) {
            if (!makeKey(p.chipId, p.timestamp).equals(key)) tmp.add(p);
        }
        pendingQueue.clear();
        pendingQueue.addAll(tmp);
    }

    // Unique mode API
    public static void setUniqueModeEnabled(boolean enabled) { uniqueModeEnabled = enabled; }
    public static boolean isUniqueModeEnabled() { return uniqueModeEnabled; }
    public static void setUniqueWindowMs(long ms) { uniqueWindowMs = ms; }

    public synchronized boolean allowRead(String chipId) {
        long now = System.currentTimeMillis();
        String key = OneDriveManager.formatChipId(chipId);
        if (uniqueModeEnabled) {
            Long last = lastSeen.get(key);
            if (last != null && (now - last) < uniqueWindowMs) {
                return false;
            }
        }
        lastSeen.put(key, now);
        return true;
    }
}
