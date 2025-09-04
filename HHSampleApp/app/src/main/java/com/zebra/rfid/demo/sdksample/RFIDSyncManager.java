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
    
    private static RFIDSyncManager instance;
    private Context context;
    private ConcurrentLinkedQueue<PendingRFID> pendingQueue;
    private Handler retryHandler;
    private boolean isRetrying = false;
    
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
     * Adiciona um novo RFID lido
     */
    public void addRFIDRead(String chipId) {
        totalReads++;
        saveCounters();
        
        // Formatar timestamp
        SimpleDateFormat dateFormat = new SimpleDateFormat("ddMMyyyy", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        Date now = new Date();
        String timestamp = dateFormat.format(now) + "," + timeFormat.format(now);
        
        if (OneDriveManager.isConfigured(context)) {
            // Tentar enviar imediatamente
            trySync(chipId, timestamp, false);
        } else {
            // Adicionar à fila se não configurado
            pendingQueue.offer(new PendingRFID(chipId, timestamp));
            updateCounters();
            notifyStatus("OneDrive não configurado", false);
        }
    }
    
    /**
     * Tenta sincronizar um RFID
     */
    private void trySync(String chipId, String timestamp, boolean isRetry) {
        String formattedChipId = OneDriveManager.formatChipId(chipId);
        
        if (!isRetry) {
            Log.d(TAG, "Tentando sincronizar RFID: " + formattedChipId);
        }
        
        OneDriveManager.saveRFIDData(context, formattedChipId, new OneDriveManager.OneDriveCallback() {
            @Override
            public void onSuccess(String message) {
                totalSent++;
                saveCounters();
                updateCounters();
                notifyStatus("RFID " + formattedChipId + " sincronizado!", true);
                notifyChipStatus(formattedChipId, true, timestamp);
                Log.d(TAG, "RFID sincronizado com sucesso: " + formattedChipId);
            }

            @Override
            public void onError(String error) {
                // Adicionar à fila de pendentes
                PendingRFID pending = new PendingRFID(formattedChipId, timestamp);
                pendingQueue.offer(pending);
                updateCounters();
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
    
    /**
     * Limpa todos os contadores
     */
    public void clearCounters() {
        totalReads = 0;
        totalSent = 0;
        pendingQueue.clear();
        saveCounters();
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
}
