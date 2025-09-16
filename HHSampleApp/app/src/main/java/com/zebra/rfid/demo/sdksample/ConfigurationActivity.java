package com.zebra.rfid.demo.sdksample;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Activity para configurar as credenciais e caminho do OneDrive
 */
public class ConfigurationActivity extends AppCompatActivity {

    private EditText editTextSftpHost;
    private EditText editTextSftpPort;
    private EditText editTextSftpUser;
    private EditText editTextSftpPassword;
    private EditText editTextSftpFileName;

    private android.widget.Switch switchEnableCamera;
    private EditText editTextPhotoFolder;

    private Button buttonSaveConfig;
    private Button buttonTestConnection;
    private Button buttonEditSftp;
    private Button buttonClearRows;
    private Button buttonDownloadFile;

    private static final String BASE_PATH = "/home/u219379728/domains/flowlive.com.br/public_html/Repositorio_RFID";

    private static final String PREFS_NAME = "OneDriveConfig";
    private static final String KEY_SFTP_HOST = "sftp_host";
    private static final String KEY_SFTP_PORT = "sftp_port";
    private static final String KEY_SFTP_USER = "sftp_user";
    private static final String KEY_SFTP_PASSWORD = "sftp_password";
    private static final String KEY_SFTP_REMOTE_PATH = "sftp_remote_path";
    private static final String KEY_ENABLE_CAMERA = "enable_camera";
    private static final String KEY_PHOTO_FOLDER = "photo_folder";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_configuration);

        // Inicializar views
        editTextSftpHost = findViewById(R.id.editTextSftpHost);
        editTextSftpPort = findViewById(R.id.editTextSftpPort);
        editTextSftpUser = findViewById(R.id.editTextSftpUser);
        editTextSftpPassword = findViewById(R.id.editTextSftpPassword);
        editTextSftpFileName = findViewById(R.id.editTextSftpFileName);

        switchEnableCamera = findViewById(R.id.switchEnableCamera);
        editTextPhotoFolder = findViewById(R.id.editTextPhotoFolder);

        buttonSaveConfig = findViewById(R.id.buttonSaveConfig);
        buttonTestConnection = findViewById(R.id.buttonTestConnection);
        buttonEditSftp = findViewById(R.id.buttonEditSftp);
        buttonClearRows = findViewById(R.id.buttonClearRows);
        buttonDownloadFile = findViewById(R.id.buttonDownloadFile);

        // Prefill e carregar
        prefillDefaults();
        loadSavedConfig();
        setSftpFieldsEnabled(false);

        // Inicializa seção de fotos
        boolean camEnabled = isCameraEnabled(this);
        switchEnableCamera.setChecked(camEnabled);
        editTextPhotoFolder.setText(getPhotoFolder(this));

        // Configurar listeners
        buttonSaveConfig.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveConfiguration();
            }
        });

        buttonTestConnection.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testSftpConnection();
            }
        });
        buttonEditSftp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean enable = !editTextSftpHost.isEnabled();
                setSftpFieldsEnabled(enable);
                buttonEditSftp.setText(enable ? "BLOQUEAR" : "EDITAR");
            }
        });

        buttonClearRows.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SharedPreferences p = getSharedPreferences("ChipRows", MODE_PRIVATE);
                p.edit().putString("rows_json", "").apply();
                Toast.makeText(ConfigurationActivity.this, "Registros limpos da tela", Toast.LENGTH_SHORT).show();
            }
        });

        buttonDownloadFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                OneDriveManager.downloadSftpToDownloads(ConfigurationActivity.this, new OneDriveManager.OneDriveCallback() {
                    @Override
                    public void onSuccess(String message) {
                        Toast.makeText(ConfigurationActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                    @Override
                    public void onError(String error) {
                        Toast.makeText(ConfigurationActivity.this, error, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    /**
     * Carrega as configurações salvas
     */
    private void loadSavedConfig() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String sftpHost = prefs.getString(KEY_SFTP_HOST, editTextSftpHost.getText().toString());
        String sftpPort = prefs.getString(KEY_SFTP_PORT, editTextSftpPort.getText().toString());
        String sftpUser = prefs.getString(KEY_SFTP_USER, editTextSftpUser.getText().toString());
        String sftpPass = prefs.getString(KEY_SFTP_PASSWORD, editTextSftpPassword.getText().toString());
        String sftpRemote = prefs.getString(KEY_SFTP_REMOTE_PATH, BASE_PATH + "/indomit_bombinhas.txt");

        editTextSftpHost.setText(sftpHost);
        editTextSftpPort.setText(sftpPort);
        editTextSftpUser.setText(sftpUser);
        editTextSftpPassword.setText(sftpPass);
        String filename = sftpRemote.substring(sftpRemote.lastIndexOf('/') + 1);
        editTextSftpFileName.setText(filename);
    }

    /**
     * Salva as configurações
     */
    private void saveConfiguration() {
        String sftpHost = editTextSftpHost.getText().toString().trim();
        String sftpPort = editTextSftpPort.getText().toString().trim();
        String sftpUser = editTextSftpUser.getText().toString().trim();
        String sftpPass = editTextSftpPassword.getText().toString().trim();
        String fileName = editTextSftpFileName.getText().toString().trim();

        if (sftpHost.isEmpty() || sftpUser.isEmpty() || sftpPort.isEmpty() || sftpPass.isEmpty() || fileName.isEmpty()) {
            Toast.makeText(this, "Preencha SFTP e nome do arquivo", Toast.LENGTH_SHORT).show();
            return;
        }

        String sftpRemote = BASE_PATH + "/" + fileName;

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_SFTP_HOST, sftpHost);
        editor.putString(KEY_SFTP_PORT, sftpPort);
        editor.putString(KEY_SFTP_USER, sftpUser);
        editor.putString(KEY_SFTP_PASSWORD, sftpPass);
        editor.putString(KEY_SFTP_REMOTE_PATH, sftpRemote);

        boolean enabledCam = switchEnableCamera != null && switchEnableCamera.isChecked();
        String photoFolder = editTextPhotoFolder != null ? editTextPhotoFolder.getText().toString().trim() : "fotos";
        if (photoFolder.startsWith("/")) photoFolder = photoFolder.substring(1);
        if (photoFolder.isEmpty()) photoFolder = "fotos";
        editor.putBoolean(KEY_ENABLE_CAMERA, enabledCam);
        editor.putString(KEY_PHOTO_FOLDER, photoFolder);

        editor.apply();

        Toast.makeText(this, "Configurações salvas com sucesso!", Toast.LENGTH_SHORT).show();
        finish();
    }

    /**
     * Testa a conexão SFTP
     */
    private void testSftpConnection() {
        String sftpHost = editTextSftpHost.getText().toString().trim();
        String sftpPort = editTextSftpPort.getText().toString().trim();
        String sftpUser = editTextSftpUser.getText().toString().trim();
        String sftpPass = editTextSftpPassword.getText().toString().trim();
        String sftpRemote = BASE_PATH + "/" + editTextSftpFileName.getText().toString().trim();

        if (sftpHost.isEmpty() || sftpPort.isEmpty() || sftpUser.isEmpty() || sftpPass.isEmpty() || sftpRemote.isEmpty()) {
            Toast.makeText(ConfigurationActivity.this, "Preencha os campos SFTP", Toast.LENGTH_SHORT).show();
            return;
        }

        OneDriveManager.testSftpConnection(sftpHost, sftpPort, sftpUser, sftpPass, sftpRemote, new OneDriveManager.OneDriveCallback() {
            @Override
            public void onSuccess(String message) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ConfigurationActivity.this, "SFTP OK", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ConfigurationActivity.this, "Erro SFTP: " + error, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    /**
     * Método estático para verificar se as configurações estão definidas
     */
    public static boolean isConfigured(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String sftpHost = prefs.getString(KEY_SFTP_HOST, "");
        String sftpRemote = prefs.getString(KEY_SFTP_REMOTE_PATH, "");
        return !sftpHost.isEmpty() && !sftpRemote.isEmpty();
    }


    public static String getSftpHost(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_SFTP_HOST, "");
    }

    public static int getSftpPort(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String p = prefs.getString(KEY_SFTP_PORT, "65002");
        try { return Integer.parseInt(p); } catch (Exception e) { return 65002; }
    }

    public static String getSftpUser(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_SFTP_USER, "");
    }

    public static String getSftpPassword(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_SFTP_PASSWORD, "");
    }

    public static String getSftpRemotePath(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_SFTP_REMOTE_PATH, "");
    }

    public static boolean isCameraEnabled(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getBoolean(KEY_ENABLE_CAMERA, false);
    }

    public static void setCameraEnabled(android.content.Context context, boolean enabled) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_ENABLE_CAMERA, enabled).apply();
    }

    public static String getPhotoFolder(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_PHOTO_FOLDER, "fotos");
    }

    public static void setPhotoFolder(android.content.Context context, String folder) {
        if (folder == null) folder = "fotos";
        folder = folder.trim();
        if (folder.startsWith("/")) folder = folder.substring(1);
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putString(KEY_PHOTO_FOLDER, folder).apply();
    }

    private void prefillDefaults() {
        if (editTextSftpHost != null) editTextSftpHost.setText("82.25.72.23");
        if (editTextSftpPort != null) editTextSftpPort.setText("65002");
        if (editTextSftpUser != null) editTextSftpUser.setText("u219379728");
        if (editTextSftpPassword != null) editTextSftpPassword.setText("Doguinh@2511");
        if (editTextSftpFileName != null) editTextSftpFileName.setText("indomit_bombinhas.txt");
    }

    @Override
    protected void onResume() {
        super.onResume();
    }

    private void setSftpFieldsEnabled(boolean enabled) {
        editTextSftpHost.setEnabled(enabled);
        editTextSftpPort.setEnabled(enabled);
        editTextSftpUser.setEnabled(enabled);
        editTextSftpPassword.setEnabled(enabled);
        editTextSftpFileName.setEnabled(true);
    }
}
