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

    private EditText editTextOneDriveToken;
    private EditText editTextFilePath;
    private Button buttonSaveConfig;
    private Button buttonTestConnection;
    
    private static final String PREFS_NAME = "OneDriveConfig";
    private static final String KEY_ONEDRIVE_TOKEN = "onedrive_token";
    private static final String KEY_FILE_PATH = "file_path";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_configuration);

        // Inicializar views
        editTextOneDriveToken = findViewById(R.id.editTextOneDriveToken);
        editTextFilePath = findViewById(R.id.editTextFilePath);
        buttonSaveConfig = findViewById(R.id.buttonSaveConfig);
        buttonTestConnection = findViewById(R.id.buttonTestConnection);

        // Carregar configurações salvas
        loadSavedConfig();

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
                testOneDriveConnection();
            }
        });
    }

    /**
     * Carrega as configurações salvas
     */
    private void loadSavedConfig() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String token = prefs.getString(KEY_ONEDRIVE_TOKEN, "");
        String filePath = prefs.getString(KEY_FILE_PATH, "");

        editTextOneDriveToken.setText(token);
        editTextFilePath.setText(filePath);
    }

    /**
     * Salva as configurações
     */
    private void saveConfiguration() {
        String token = editTextOneDriveToken.getText().toString().trim();
        String filePath = editTextFilePath.getText().toString().trim();

        if (filePath.isEmpty()) {
            Toast.makeText(this, "Por favor, insira o caminho do arquivo", Toast.LENGTH_SHORT).show();
            return;
        }

        String low = filePath.toLowerCase();
        boolean isHttp = low.startsWith("http://") || low.startsWith("https://");
        boolean needsToken = !isHttp; // URLs externas não precisam de token

        if (needsToken && token.isEmpty()) {
            Toast.makeText(this, "Insira o token do OneDrive para caminhos OneDrive", Toast.LENGTH_SHORT).show();
            return;
        }

        // Salvar nas preferências
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_ONEDRIVE_TOKEN, token);
        editor.putString(KEY_FILE_PATH, filePath);
        editor.apply();

        Toast.makeText(this, "Configurações salvas com sucesso!", Toast.LENGTH_SHORT).show();
        finish(); // Volta para a tela anterior
    }

    /**
     * Testa a conexão com OneDrive
     */
    private void testOneDriveConnection() {
        String token = editTextOneDriveToken.getText().toString().trim();
        String filePath = editTextFilePath.getText().toString().trim();

        if (filePath.toLowerCase().startsWith("http://") || filePath.toLowerCase().startsWith("https://")) {
            OneDriveManager.testExternalConnection(filePath, new OneDriveManager.OneDriveCallback() {
                @Override
                public void onSuccess(String message) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(ConfigurationActivity.this, "Acesso HTTP OK", Toast.LENGTH_SHORT).show();
                        }
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(ConfigurationActivity.this, "Erro HTTP: " + error, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });
            return;
        }

        if (token.isEmpty()) {
            Toast.makeText(this, "Por favor, insira o token do OneDrive", Toast.LENGTH_SHORT).show();
            return;
        }

        OneDriveManager.testConnection(this, token, new OneDriveManager.OneDriveCallback() {
            @Override
            public void onSuccess(String message) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ConfigurationActivity.this, "Conexão com OneDrive OK!", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(ConfigurationActivity.this, "Erro na conexão: " + error, Toast.LENGTH_LONG).show();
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
        String token = prefs.getString(KEY_ONEDRIVE_TOKEN, "");
        String filePath = prefs.getString(KEY_FILE_PATH, "");
        if (filePath == null || filePath.trim().isEmpty()) return false;
        String low = filePath.toLowerCase();
        boolean isHttp = low.startsWith("http://") || low.startsWith("https://");
        return isHttp || (!token.isEmpty() && !filePath.isEmpty());
    }

    /**
     * Método estático para obter o token
     */
    public static String getOneDriveToken(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_ONEDRIVE_TOKEN, "");
    }

    /**
     * Método estático para obter o caminho do arquivo
     */
    public static String getFilePath(android.content.Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_FILE_PATH, "");
    }
}
