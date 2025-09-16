package com.zebra.rfid.demo.sdksample;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.zebra.rfid.api3.TagData;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_BT = 1001;
    private static final int REQ_CAMERA = 1002;

    // UI
    TextView statusTextViewRFID; // usado por RFIDHandler
    private TextView batteryStatus;
    private TextView oneDriveStatus;
    private TextView editTextRfid;
    private TextView tagIdLabel;
    private TextView readingTimeLabel;
    private TextView syncStatus;
    private Button buttonUniqueMode;

    // RFID
    private RFIDHandler rfidHandler = new RFIDHandler();
    private RFIDSyncManager syncManager;

    private static class ChipRow {
        String chipId; String timestamp; boolean sent; boolean photo;
        ChipRow(String c, String t, boolean s){chipId=c;timestamp=t;sent=s;photo=false;}
        ChipRow(String c, String t, boolean s, boolean p){chipId=c;timestamp=t;sent=s;photo=p;}
    }
    private java.util.ArrayList<ChipRow> chipRows = new java.util.ArrayList<>();
    private static final int MAX_ROWS = 200;
    private static final int CHIP_COL_WIDTH = 30;
    private static final String PREFS_ROWS = "ChipRows";
    private static final String KEY_ROWS_JSON = "rows_json";
    private static final String PREFS_BATTERY = "BatteryPrefs";
    private static final String KEY_BATTERY_LEVEL = "level";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Bind views
        statusTextViewRFID = findViewById(R.id.textViewStatusrfid);
        batteryStatus = findViewById(R.id.batteryStatus);
        oneDriveStatus = findViewById(R.id.oneDriveStatus);
        editTextRfid = findViewById(R.id.edittextrfid);
        tagIdLabel = findViewById(R.id.TagID);
        readingTimeLabel = findViewById(R.id.ReadingTime);
        syncStatus = findViewById(R.id.syncStatus);
        buttonUniqueMode = findViewById(R.id.buttonUniqueMode);

        // Carregar lista salva
        loadRowsFromPrefs();
        renderRows();
        loadBatteryFromPrefs();

        // Config button
        Button buttonConfig = findViewById(R.id.buttonConfig);
        buttonConfig.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ConfigurationActivity.class));
            }
        });

        // Unique mode toggle
        buttonUniqueMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean enabled = !RFIDSyncManager.isUniqueModeEnabled();
                RFIDSyncManager.setUniqueModeEnabled(enabled);
                updateUniqueModeButton();
            }
        });
        updateUniqueModeButton();

        // Sync manager
        syncManager = RFIDSyncManager.getInstance(getApplicationContext());
        syncManager.setSyncStatusListener(new RFIDSyncManager.SyncStatusListener() {
            @Override
            public void onCountersUpdated(int totalReads, int pendingCount, int totalSent) {
                if (syncStatus != null) {
                    syncStatus.setText("Lidas:" + totalReads + " Pend:" + pendingCount + " Env:" + totalSent);
                }
            }
            @Override
            public void onSyncStatusChanged(String status, boolean success) {
                if (oneDriveStatus == null) return;
                if (success && status != null && status.startsWith("RFID ")) {
                    return; // não exibir "RFID ... sincronizado!"
                }
                oneDriveStatus.setText(status);
                oneDriveStatus.setTextColor(getResources().getColor(success ? R.color.success_color : R.color.error_color));
            }
            @Override
            public void onChipStatusChanged(String chipId, boolean sent, String timestamp) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (sent) {
                            markRowSent(chipId, timestamp);
                        } else {
                            upsertRow(chipId, timestamp, false);
                        }
                        renderRows();
                    }
                });
            }
        });

        // Show initial config status
        updateConfigStatus();

        // Init RFID only after runtime permissions
        if (hasBtPermissions()) {
            initRfid();
        } else {
            requestBtPermissions();
        }
    }

    private void initRfid() {
        rfidHandler.setMainActivity(this);
        rfidHandler.onCreate(this);
    }

    private boolean hasBtPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
        } else {
            // For older versions, no runtime BT perms (location may be needed for BLE scanning; not used here)
            return true;
        }
    }

    private void requestBtPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN},
                    REQ_BT);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_BT) {
            boolean granted = true;
            for (int r : grantResults) granted &= (r == PackageManager.PERMISSION_GRANTED);
            if (granted) initRfid(); else Toast.makeText(this, "Permissões Bluetooth negadas", Toast.LENGTH_LONG).show();
        } else if (requestCode == REQ_CAMERA) {
            boolean granted = true;
            for (int r : grantResults) granted &= (r == PackageManager.PERMISSION_GRANTED);
            if (!granted) {
                Toast.makeText(this, "Permissão de câmera negada", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
    }

    private void maybeCaptureAndUpload(String chipId, String timestamp) {
        if (!hasCameraPermission()) {
            requestCameraPermission();
            return;
        }
        CameraCaptureManager mgr = CameraCaptureManager.getInstance(getApplicationContext());
        mgr.init(this, new Runnable() {
            @Override public void run() {
                mgr.captureJpeg(new CameraCaptureManager.CaptureCallback() {
                    @Override public void onCaptured(byte[] jpegBytes) {
                        OcrUtils.extractBibFromJpegBytes(MainActivity.this, jpegBytes, new OcrUtils.OcrCallback() {
                            @Override public void onResult(String bibNumber) {
                                String finalName;
                                String dtPrefix = timestamp.replace(",", "_");
                                if (bibNumber != null && !bibNumber.trim().isEmpty()) {
                                    String bib = bibNumber.trim();
                                    finalName = dtPrefix + "_" + bib + ".jpg";
                                } else {
                                    String safeChip = chipId.replace("/", "_").replace(" ", "");
                                    finalName = dtPrefix + "_" + safeChip + ".jpg";
                                }
                                String remoteTxt = ConfigurationActivity.getSftpRemotePath(MainActivity.this);
                                String baseDir = remoteTxt.contains("/") ? remoteTxt.substring(0, remoteTxt.lastIndexOf('/')) : ".";
                                String folder = ConfigurationActivity.getPhotoFolder(MainActivity.this);
                                if (folder.startsWith("/")) folder = folder.substring(1);
                                String remoteDir = baseDir + "/" + folder;
                                final String folderFinal = folder;
                                final String remoteDirFinal = remoteDir;
                                final String finalNameFinal = finalName;
                                OneDriveManager.uploadPhotoBytes(MainActivity.this, jpegBytes, remoteDirFinal, finalNameFinal, new OneDriveManager.OneDriveCallback() {
                                    @Override public void onSuccess(String message) {
                                        final String folderAndName = folderFinal + "/" + finalNameFinal;
                                        runOnUiThread(new Runnable() {
                                            @Override public void run() {
                                                markRowPhotoSent(chipId, timestamp);
                                                renderRows();
                                                if (oneDriveStatus != null) {
                                                    oneDriveStatus.setText("FOTO enviada: " + folderAndName);
                                                    oneDriveStatus.setTextColor(getResources().getColor(R.color.success_color));
                                                }
                                            }
                                        });
                                    }
                                    @Override public void onError(String error) {
                                        runOnUiThread(() -> {
                                            if (oneDriveStatus != null) {
                                                oneDriveStatus.setText("Erro foto: " + error);
                                                oneDriveStatus.setTextColor(getResources().getColor(R.color.error_color));
                                            }
                                        });
                                    }
                                });
                            }
                            @Override public void onError(String error) {
                                String remoteTxt = ConfigurationActivity.getSftpRemotePath(MainActivity.this);
                                String baseDir = remoteTxt.contains("/") ? remoteTxt.substring(0, remoteTxt.lastIndexOf('/')) : ".";
                                String folder = ConfigurationActivity.getPhotoFolder(MainActivity.this);
                                if (folder.startsWith("/")) folder = folder.substring(1);
                                String remoteDir = baseDir + "/" + folder;
                                String safeChip = chipId.replace("/", "_").replace(" ", "");
                                String dtPrefix = timestamp.replace(",", "_");
                                String fileName = dtPrefix + "_" + safeChip + ".jpg";
                                final String folderFinal2 = folder;
                                final String remoteDirFinal2 = remoteDir;
                                final String fileNameFinal = fileName;
                                OneDriveManager.uploadPhotoBytes(MainActivity.this, jpegBytes, remoteDirFinal2, fileNameFinal, new OneDriveManager.OneDriveCallback() {
                                    @Override public void onSuccess(String message) {
                                        final String folderAndName = folderFinal2 + "/" + fileNameFinal;
                                        runOnUiThread(new Runnable() {
                                            @Override public void run() {
                                                markRowPhotoSent(chipId, timestamp);
                                                renderRows();
                                                if (oneDriveStatus != null) {
                                                    oneDriveStatus.setText("FOTO enviada: " + folderAndName);
                                                    oneDriveStatus.setTextColor(getResources().getColor(R.color.success_color));
                                                }
                                            }
                                        });
                                    }
                                    @Override public void onError(String error) {
                                        runOnUiThread(() -> {
                                            if (oneDriveStatus != null) {
                                                oneDriveStatus.setText("Erro foto: " + error);
                                                oneDriveStatus.setTextColor(getResources().getColor(R.color.error_color));
                                            }
                                        });
                                    }
                                });
                            }
                        });
                    }
                    @Override public void onError(String error) { }
                });
            }
        }, err -> { });
    }

    private void updateConfigStatus() {
        boolean configured = OneDriveManager.isConfigured(this);
        if (oneDriveStatus != null) {
            oneDriveStatus.setText(configured ? "Configurado" : "Não configurado");
            oneDriveStatus.setTextColor(getResources().getColor(configured ? R.color.success_color : R.color.error_color));
        }
    }

    private void updateUniqueModeButton() {
        boolean enabled = RFIDSyncManager.isUniqueModeEnabled();
        if (buttonUniqueMode != null) {
            buttonUniqueMode.setText(enabled ? "MODO ÚNICO: ON" : "MODO ÚNICO: OFF");
        }
    }

    // Buttons in layout
    public void StartInventory(View view) { rfidHandler.performInventory(); }
    public void StopInventory(View view) { rfidHandler.stopInventory(); }
    public void testFunction(View view) { rfidHandler.testFunction(); }

    // Lista de chips com status
    private void upsertRow(String chipId, String timestamp, boolean sent) {
        // Sempre adiciona uma nova linha; não consolida duplicados
        chipRows.add(0, new ChipRow(chipId, timestamp, sent));
        while (chipRows.size() > MAX_ROWS) chipRows.remove(chipRows.size() - 1);
    }

    private void markRowSent(String chipId, String timestamp) {
        for (ChipRow r : chipRows) {
            if (r.chipId.equals(chipId) && r.timestamp.equals(timestamp) && !r.sent) {
                r.sent = true;
                return;
            }
        }
        upsertRow(chipId, timestamp, true);
    }

    private void markRowPhotoSent(String chipId, String timestamp) {
        for (ChipRow r : chipRows) {
            if (r.chipId.equals(chipId) && r.timestamp.equals(timestamp)) {
                r.photo = true;
                return;
            }
        }
        // se não existir linha ainda, cria marcada como enviada e com foto
        ChipRow nr = new ChipRow(chipId, timestamp, true, true);
        chipRows.add(0, nr);
        while (chipRows.size() > MAX_ROWS) chipRows.remove(chipRows.size() - 1);
    }
    private void renderRows() {
        if (editTextRfid == null) return;
        StringBuilder sb = new StringBuilder();
        for (ChipRow r : chipRows) {
            if (!r.sent) continue; // exibir apenas o que subiu
            String timeOnly = r.timestamp;
            int idx = timeOnly.indexOf(',');
            if (idx >= 0 && idx + 1 < timeOnly.length()) {
                timeOnly = timeOnly.substring(idx + 1);
            }
            String ok = "✅" + (r.photo ? "📷" : "");
            String line = String.format(java.util.Locale.getDefault(), "%-" + CHIP_COL_WIDTH + "s  %8s  %s", r.chipId, timeOnly, ok);
            sb.append(line).append('\n');
        }
        editTextRfid.setText(sb.toString());
        saveRowsToPrefs();
    }

    // Callbacks from RFIDHandler
    public void handleTagdata(final TagData[] tagData) {
        if (tagData == null || tagData.length == 0) return;
        runOnUiThread(new Runnable() {
            @Override public void run() {
                for (TagData t : tagData) {
                    if (t == null) continue;
                    String rawId = t.getTagID();
                    String id = OneDriveManager.formatChipId(rawId);
                    // Single-shot: ignore duplicates within window BEFORE UI
                    if (syncManager != null && !syncManager.allowRead(id)) {
                        continue;
                    }
                    long now = System.currentTimeMillis();
                    java.text.SimpleDateFormat tf = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault());
                    String time = tf.format(new java.util.Date(now));
                    if (tagIdLabel != null) tagIdLabel.setText("TAG ID: " + id);
                    if (readingTimeLabel != null) readingTimeLabel.setText("HORA: " + time);
                    // Timestamp único para UI e sync
                    java.text.SimpleDateFormat dfDate = new java.text.SimpleDateFormat("ddMMyyyy", java.util.Locale.getDefault());
                    String ts = dfDate.format(new java.util.Date(now)) + "," + time;
                    if (syncManager != null) {
                        syncManager.addRFIDRead(id, ts);
                    }
                    if (ConfigurationActivity.isCameraEnabled(MainActivity.this)) {
                        maybeCaptureAndUpload(id, ts);
                    }
                }
            }
        });
    }

    public void handleTriggerPress(boolean pressed) {
        if (pressed) {
            rfidHandler.performInventory();
        } else {
            rfidHandler.stopInventory();
        }
    }

    public void barcodeData(final String val) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                Toast.makeText(MainActivity.this, "BARCODE: " + val, Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void sendToast(final String val) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                Toast.makeText(MainActivity.this, val, Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void updateBatteryLevel(final int level) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (batteryStatus != null) batteryStatus.setText(level + "%");
                try {
                    SharedPreferences p = getSharedPreferences(PREFS_BATTERY, MODE_PRIVATE);
                    p.edit().putInt(KEY_BATTERY_LEVEL, level).apply();
                } catch (Exception ignore) { }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateConfigStatus();
        loadRowsFromPrefs();
        renderRows();
        if (hasBtPermissions()) {
            String status = rfidHandler.onResume();
            if (statusTextViewRFID != null && status != null && !status.isEmpty()) {
                statusTextViewRFID.setText(status);
            }
            loadBatteryFromPrefs();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        rfidHandler.onPause();
        saveRowsToPrefs();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        rfidHandler.onDestroy();
        saveRowsToPrefs();
    }

    private void saveRowsToPrefs() {
        try {
            JSONArray arr = new JSONArray();
            int limit = Math.min(chipRows.size(), MAX_ROWS);
            for (int i = 0; i < limit; i++) {
                ChipRow r = chipRows.get(i);
                JSONObject o = new JSONObject();
                o.put("c", r.chipId);
                o.put("t", r.timestamp);
                o.put("s", r.sent);
                o.put("p", r.photo);
                arr.put(o);
            }
            SharedPreferences prefs = getSharedPreferences(PREFS_ROWS, MODE_PRIVATE);
            prefs.edit().putString(KEY_ROWS_JSON, arr.toString()).apply();
        } catch (Exception ignore) { }
    }

    private void loadBatteryFromPrefs() {
        try {
            SharedPreferences p = getSharedPreferences(PREFS_BATTERY, MODE_PRIVATE);
            int level = p.getInt(KEY_BATTERY_LEVEL, -1);
            if (level >= 0 && batteryStatus != null) batteryStatus.setText(level + "%");
        } catch (Exception ignore) { }
    }

    private void loadRowsFromPrefs() {
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS_ROWS, MODE_PRIVATE);
            String json = prefs.getString(KEY_ROWS_JSON, "");
            chipRows.clear();
            if (json == null || json.isEmpty()) return;
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String c = o.optString("c", "");
                String t = o.optString("t", "");
                boolean s = o.optBoolean("s", false);
                boolean p = o.optBoolean("p", false);
                chipRows.add(new ChipRow(c, t, s, p));
            }
        } catch (Exception ignore) { }
    }
}
