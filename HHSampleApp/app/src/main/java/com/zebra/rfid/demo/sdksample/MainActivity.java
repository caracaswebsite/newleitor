package com.zebra.rfid.demo.sdksample;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.zebra.rfid.api3.TagData;
import com.zebra.scannercontrol.SDKHandler;


/**
 * Sample app to connect to the reader,to do inventory and basic barcode scan
 * We can also set antenna settings and singulation control
 * */

public class MainActivity extends AppCompatActivity implements RFIDHandler.ResponseHandlerInterface {

    public TextView statusTextViewRFID = null;
    public TextView textrfid;
    public TextView syncStatus, oneDriveStatus;
    public TextView batteryStatus;
    public Button buttonConfig, buttonUniqueMode;
    RFIDHandler rfidHandler;
    RFIDSyncManager syncManager;
    final static String TAG = "RFID_SAMPLE";
    public static SDKHandler sdkHandler;
    private static final int BLUETOOTH_PERMISSION_REQUEST_CODE = 100;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // RFID Handler
        statusTextViewRFID = (TextView) findViewById(R.id.textViewStatusrfid);
        textrfid = (TextView) findViewById(R.id.edittextrfid);

        // OneDrive Status Elements
        syncStatus = (TextView) findViewById(R.id.syncStatus);
        oneDriveStatus = (TextView) findViewById(R.id.oneDriveStatus);
        buttonConfig = (Button) findViewById(R.id.buttonConfig);
        batteryStatus = (TextView) findViewById(R.id.batteryStatus);
        buttonUniqueMode = (Button) findViewById(R.id.buttonUniqueMode);

        // Configure button clicks
        buttonConfig.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openConfiguration();
            }
        });

        // Initialize RFID Sync Manager
        syncManager = RFIDSyncManager.getInstance(this);
        syncManager.setSyncStatusListener(new RFIDSyncManager.SyncStatusListener() {
            @Override
            public void onCountersUpdated(int totalReads, int pendingCount, int totalSent) {
                // Counter display removed per user request
            }

            @Override
            public void onSyncStatusChanged(String status, boolean success) {
                updateSyncStatus(status, success);
            }

            @Override
            public void onChipStatusChanged(String chipId, boolean sent, String timestamp) {
                updateChipStatusDisplay(chipId, sent, timestamp);
            }
        });

        rfidHandler = new RFIDHandler();
        rfidHandler.setMainActivity(this); // Para callback de sincronização
        //rfidHandler.onCreate(this);

        if (buttonUniqueMode != null) {
            updateUniqueModeButton();
            buttonUniqueMode.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    RFIDSyncManager.setUniqueModeEnabled(!RFIDSyncManager.isUniqueModeEnabled());
                    updateUniqueModeButton();
                }
            });
        }

        //Scanner Initializations
        //Handling Runtime BT permissions for Android 12 and higher
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S){
            if (ContextCompat.checkSelfPermission(this,
                    Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}, BLUETOOTH_PERMISSION_REQUEST_CODE);
            }else{
                rfidHandler.onCreate(this);
            }

        }else{
            rfidHandler.onCreate(this);
        }

    }

    public void updateBatteryLevel(final int level) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (batteryStatus != null) {
                    batteryStatus.setText(level + "%");
                    int color = getResources().getColor(level <= 20 ? R.color.error_color : R.color.text_primary);
                    batteryStatus.setTextColor(color);
                }
            }
        });
    }

    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {

        if(requestCode == BLUETOOTH_PERMISSION_REQUEST_CODE){
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                rfidHandler.onCreate(this);
            }
            else {
                Toast.makeText(this, "Bluetooth Permissions not granted", Toast.LENGTH_SHORT).show();
            }
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        //noinspection SimplifiableIfStatement
        if (id == R.id.antenna_settings) {
            String result = rfidHandler.Test1();
            Toast.makeText(this,result,Toast.LENGTH_SHORT).show();
            return true;
        }

        if (id == R.id.Singulation_control) {
            String result = rfidHandler.Test2();
            Toast.makeText(this,result,Toast.LENGTH_SHORT).show();
            return true;
        }
        if (id == R.id.Default) {
            String result = rfidHandler.Defaults();
            Toast.makeText(this,result,Toast.LENGTH_SHORT).show();
            return true;
        }

        if (id == R.id.clear_counters) {
            syncManager.clearCounters();
            Toast.makeText(this, "Contadores limpos!", Toast.LENGTH_SHORT).show();
            return true;
        }

        if (id == R.id.force_retry) {
            syncManager.forceRetryAll();
            Toast.makeText(this, "Forçando reenvio de pendentes...", Toast.LENGTH_SHORT).show();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }


    @Override
    protected void onPause() {
        super.onPause();
        //rfidHandler.onPause();
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        String result = rfidHandler.onResume();
        statusTextViewRFID.setText(result);
        updateOneDriveStatus(); // Atualizar status OneDrive
    }

    /**
     * Abre a tela de configuração OneDrive
     */
    private void openConfiguration() {
        Intent intent = new Intent(this, ConfigurationActivity.class);
        startActivity(intent);
    }

    /**
     * Atualiza o status da sincronização OneDrive
     */
    public void updateOneDriveStatus() {
        if (OneDriveManager.isConfigured(this)) {
            oneDriveStatus.setText("Configurado");
            oneDriveStatus.setTextColor(getResources().getColor(R.color.success_color));
            syncStatus.setText("Online");
            syncStatus.setBackground(getResources().getDrawable(R.drawable.purple_button_background));
        } else {
            oneDriveStatus.setText("Não configurado");
            oneDriveStatus.setTextColor(getResources().getColor(R.color.error_color));
            syncStatus.setText("Offline");
            syncStatus.setBackgroundColor(getResources().getColor(R.color.error_color));
        }
    }

    /**
     * Callback para atualizar status de sincronização
     */
    public void updateSyncStatus(String status, boolean success) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (success) {
                    syncStatus.setText("Sincronizado");
                    syncStatus.setBackground(getResources().getDrawable(R.drawable.purple_button_background));
                } else {
                    syncStatus.setText("Erro Sync");
                    syncStatus.setBackgroundColor(getResources().getColor(R.color.error_color));
                }
                Toast.makeText(MainActivity.this, status, Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Atualiza o status visual de um chip específico na lista
     */
    private void updateChipStatusDisplay(String chipId, boolean sent, String timestamp) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                String currentText = textrfid.getText().toString();
                String statusIcon = sent ? "✅" : "⏳";

                // Encontrar e atualizar a linha do chip específico
                String[] lines = currentText.split("\n");
                StringBuilder updatedText = new StringBuilder();

                for (String line : lines) {
                    if (line.contains(chipId)) {
                        // Substituir o emoji de status na linha
                        String updatedLine = line.replaceAll("[📤❌⏳✅]", statusIcon);
                        updatedText.append(updatedLine).append("\n");
                    } else {
                        updatedText.append(line).append("\n");
                    }
                }

                textrfid.setText(updatedText.toString());
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        rfidHandler.onDestroy();
    }

    public void StartInventory(View view)
    {
        textrfid.setText("");
        rfidHandler.performInventory();
        //   rfidHandler.MultiTag();
    }
    public void scanCode(View view){
        rfidHandler.scanCode();

    }



    public void testFunction(View view){
        rfidHandler.testFunction();
    }

    public void StopInventory(View view){
        rfidHandler.stopInventory();
    }

    @Override
    public void handleTagdata(TagData[] tagData) {
        final StringBuilder sb = new StringBuilder();

        // Formatar hora atual
        java.text.SimpleDateFormat timeFormat = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault());
        String currentTime = timeFormat.format(new java.util.Date());

        for (int index = 0; index < tagData.length; index++) {
            String tagId = tagData[index].getTagID();
            if (!syncManager.allowRead(tagId)) continue;
            String formattedChipId = OneDriveManager.formatChipId(tagId);

            // Exibir TAG ID com status e hora da leitura
            String status = OneDriveManager.isConfigured(this) ? "📤" : "❌"; // Emoji para indicar se vai tentar enviar
            sb.append(formattedChipId + " " + status + " , " + currentTime + "\n");

            // Usar RFIDSyncManager para gerenciar a sincronização
            syncManager.addRFIDRead(tagId);
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                textrfid.append(sb.toString());
            }
        });
    }

    @Override
    public void handleTriggerPress(boolean pressed) {
        if (pressed) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    textrfid.setText("");
                }
            });
            rfidHandler.performInventory();
        } else
            rfidHandler.stopInventory();
    }

    @Override
    public void barcodeData(String val) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, "Barcode: "+val, Toast.LENGTH_SHORT).show();
            }
        });

    }

    @Override
    public void sendToast(String val) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this,val,Toast.LENGTH_SHORT).show();
            }
        });

    }



}
