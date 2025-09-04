package com.zebra.rfid.demo.sdksample;

import android.content.Context;
import android.os.AsyncTask;
import android.util.Log;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import org.json.JSONObject;
import android.util.Base64;

/**
 * Gerenciador para comunicação com OneDrive API
 */
public class OneDriveManager {

    private static final String TAG = "OneDriveManager";
    private static final String ONEDRIVE_API_BASE = "https://graph.microsoft.com/v1.0";

    /**
     * Interface para callbacks das operações OneDrive
     */
    public interface OneDriveCallback {
        void onSuccess(String message);
        void onError(String error);
    }

    /**
     * Testa a conexão com OneDrive
     */
    public static void testConnection(Context context, String token, OneDriveCallback callback) {
        new AsyncTask<Void, Void, String>() {
            private boolean success = false;

            @Override
            protected String doInBackground(Void... voids) {
                try {
                    // Primeiro testa acesso básico
                    URL url = new URL(ONEDRIVE_API_BASE + "/me/drive");
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                    connection.setRequestProperty("Content-Type", "application/json");

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "Drive access response: " + responseCode);

                    if (responseCode == 200) {
                        // Agora testa permissão para criar/modificar arquivos
                        return testFilePermissions(token);
                    } else {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
                        StringBuilder response = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                        reader.close();

                        String errorMsg;
                        switch (responseCode) {
                            case 401:
                                errorMsg = "Token inválido ou expirado. Gere um novo token.";
                                break;
                            case 403:
                                errorMsg = "Token sem permissões necessárias. Use escopo Files.ReadWrite.";
                                break;
                            default:
                                errorMsg = "Erro " + responseCode + ": " + response.toString();
                        }
                        return errorMsg;
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao testar conexão OneDrive", e);
                    return "Erro de conexão: " + e.getMessage();
                }
            }

            private String testFilePermissions(String token) {
                try {
                    // Testa criação de arquivo temporário
                    String testPath = "/me/drive/root:/test_rfid_connection.txt";
                    URL url = new URL(ONEDRIVE_API_BASE + testPath + ":/content");
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("PUT");
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                    connection.setRequestProperty("Content-Type", "text/plain; charset=UTF-8");
                    connection.setDoOutput(true);

                    // Enviar conteúdo de teste
                    String testContent = "Teste de conexão RFID - " + new Date().toString();
                    try (DataOutputStream os = new DataOutputStream(connection.getOutputStream())) {
                        os.write(testContent.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                    }

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "File write test response: " + responseCode);

                    if (responseCode == 200 || responseCode == 201) {
                        success = true;
                        return "✅ Conexão OneDrive OK! Token válido com permissões de escrita.";
                    } else {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
                        StringBuilder response = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                        reader.close();
                        return "❌ Token sem permissão de escrita. Código: " + responseCode + " - " + response.toString();
                    }
                } catch (Exception e) {
                    return "❌ Erro ao testar escrita: " + e.getMessage();
                }
            }

            @Override
            protected void onPostExecute(String result) {
                if (success) {
                    callback.onSuccess(result);
                } else {
                    callback.onError(result);
                }
            }
        }.execute();
    }

    /**
     * Salva dados RFID no arquivo OneDrive
     */
    public static void saveRFIDData(Context context, String chipId, OneDriveCallback callback) {
        String token = ConfigurationActivity.getOneDriveToken(context);
        String filePath = ConfigurationActivity.getFilePath(context);

        if (token.isEmpty() || filePath.isEmpty()) {
            callback.onError("Configurações OneDrive não definidas. Configure nas Configurações.");
            return;
        }

        // Formatar data e hora
        SimpleDateFormat dateFormat = new SimpleDateFormat("ddMMyyyy", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        Date now = new Date();
        String date = dateFormat.format(now);
        String time = timeFormat.format(now);

        // Criar linha CSV
        String csvLine = date + "," + time + "," + chipId + "\n";

        new AsyncTask<Void, Void, String>() {
            private boolean success = false;

            @Override
            protected String doInBackground(Void... voids) {
                try {
                    // Primeiro, tentar obter o conteúdo existente do arquivo
                    String existingContent = getFileContent(token, filePath);
                    String newContent = existingContent + csvLine;

                    // Agora, fazer upload do novo conteúdo
                    return uploadFile(token, filePath, newContent);
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao salvar dados RFID", e);
                    return "Erro ao salvar: " + e.getMessage();
                }
            }

            @Override
            protected void onPostExecute(String result) {
                if (success) {
                    callback.onSuccess(result);
                } else {
                    callback.onError(result);
                }
            }

            private String getFileContent(String token, String filePath) {
                try {
                    // Corrigir formato do caminho OneDrive
                    String correctedPath = formatOneDrivePath(filePath);
                    String finalUrl = ONEDRIVE_API_BASE + correctedPath + ":/content";

                    URL url = new URL(finalUrl);
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setRequestProperty("Authorization", "Bearer " + token);

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "Get file response: " + responseCode + " for URL: " + finalUrl);

                    if (responseCode == 200) {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                        StringBuilder content = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            content.append(line).append("\n");
                        }
                        reader.close();
                        return content.toString();
                    } else if (responseCode == 404) {
                        // Arquivo não existe ainda, retornar string vazia
                        Log.d(TAG, "Arquivo não existe, será criado: " + correctedPath);
                        return "";
                    } else {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
                        StringBuilder response = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                        reader.close();
                        Log.w(TAG, "Erro ao obter conteúdo do arquivo: " + responseCode + " - " + response.toString());
                        return "";
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao obter conteúdo do arquivo", e);
                    return "";
                }
            }

            private String uploadFile(String token, String filePath, String content) {
                try {
                    // Corrigir formato do caminho OneDrive
                    String correctedPath = formatOneDrivePath(filePath);
                    // Não adicionar :/content se já estiver no path
                    String finalUrl = correctedPath.endsWith(":/content") ?
                        ONEDRIVE_API_BASE + correctedPath :
                        ONEDRIVE_API_BASE + correctedPath + ":/content";

                    URL url = new URL(finalUrl);
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("PUT");
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                    connection.setRequestProperty("Content-Type", "text/plain; charset=UTF-8");
                    connection.setDoOutput(true);

                    Log.d(TAG, "Uploading to URL: " + finalUrl);
                    Log.d(TAG, "Original path: " + filePath + " -> Corrected: " + correctedPath);

                    // Enviar conteúdo
                    try (DataOutputStream os = new DataOutputStream(connection.getOutputStream())) {
                        os.write(content.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                    }

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "Upload Response Code: " + responseCode);

                    if (responseCode == 200 || responseCode == 201) {
                        success = true;
                        return "RFID " + chipId + " salvo com sucesso!";
                    } else {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
                        StringBuilder response = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                        reader.close();

                        String errorDetails = response.toString();
                        String errorMsg;

                        // Mensagens específicas para códigos de erro comuns
                        switch (responseCode) {
                            case 400:
                                errorMsg = "Erro 400: Requisição inválida. Verifique o caminho do arquivo.";
                                break;
                            case 401:
                                errorMsg = "Erro 401: Token expirado ou inválido. Atualize o token OneDrive.";
                                break;
                            case 403:
                                errorMsg = "Erro 403: Sem permissão. Verifique as permissões do token.";
                                break;
                            case 404:
                                errorMsg = "Erro 404: Caminho não encontrado. Verifique o caminho do arquivo.";
                                break;
                            default:
                                errorMsg = "Erro " + responseCode + ": " + errorDetails;
                        }

                        Log.e(TAG, "Upload error - Code: " + responseCode + ", Details: " + errorDetails);
                        return errorMsg;
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao fazer upload do arquivo", e);
                    return "Erro no upload: " + e.getMessage();
                }
            }
        }.execute();
    }

    /**
     * Formatar chip ID removendo espaços e caracteres especiais
     */
    public static String formatChipId(String rawChipId) {
        if (rawChipId == null) return "";
        // Remove espaços, vírgulas e outros caracteres, mantém apenas números/letras
        return rawChipId.replaceAll("[^A-Fa-f0-9]", "").trim();
    }

    /**
     * Verificar se as configurações estão válidas
     */
    public static boolean isConfigured(Context context) {
        return ConfigurationActivity.isConfigured(context);
    }

    /**
     * Formata o caminho do arquivo para o formato correto da API OneDrive
     */
    private static String formatOneDrivePath(String userPath) {
        if (userPath == null || userPath.trim().isEmpty()) {
            return "/me/drive/root:/dados_rfid.txt";
        }

        String p = userPath.trim();
        // Remover sufixo ":/content" caso o usuário tenha colado uma URL completa
        if (p.endsWith(":/content")) {
            p = p.substring(0, p.length() - ":/content".length());
        }
        // Se usuário colou a URL completa do Graph, extrair apenas a parte do caminho após v1.0
        String apiMarker = "/v1.0";
        int apiIdx = p.indexOf(apiMarker);
        if (p.startsWith("http://") || p.startsWith("https://")) {
            if (apiIdx > -1) {
                p = p.substring(apiIdx + apiMarker.length());
            }
        }

        // Normalizar barras
        p = p.replace('\\', '/');

        // Se já contém "/drive/root:", retirar o prefixo para extrair caminho relativo
        int rootIdx = p.indexOf("/drive/root:");
        if (rootIdx >= 0) {
            p = p.substring(rootIdx + "/drive/root:".length());
        }
        if (p.startsWith("me/drive/root:")) {
            p = p.substring("me/drive/root:".length());
        }
        if (p.startsWith("/me/drive/root:")) {
            p = p.substring("/me/drive/root:".length());
        }
        // Corrigir paths incorretos começando com "drive/items"
        if (p.startsWith("drive/items/")) {
            p = p.substring("drive/items/".length());
        }
        if (p.startsWith("/drive/items/")) {
            p = p.substring("/drive/items/".length());
        }

        // Remover barras extras do início e fim
        while (p.startsWith("/")) {
            p = p.substring(1);
        }
        while (p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }

        // Se está vazio após limpeza, usar nome padrão
        if (p.isEmpty()) {
            p = "dados_rfid.txt";
        }

        // Garantir que termina com .txt
        if (!p.toLowerCase(Locale.ROOT).endsWith(".txt")) {
            p += ".txt";
        }

        // URL-encode por segmento para suportar espaços e acentuação, preservando "/"
        String encodedPath = encodePathSegments(p);
        String finalPath = "/me/drive/root:/" + encodedPath;

        Log.d(TAG, "Caminho original: '" + userPath + "' -> Normalizado: '" + finalPath + "'");
        return finalPath;
    }

    private static String encodePathSegments(String path) {
        String[] parts = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String seg = parts[i];
            try {
                String enc = URLEncoder.encode(seg, "UTF-8").replace("+", "%20");
                if (i > 0) sb.append('/');
                sb.append(enc);
            } catch (Exception e) {
                if (i > 0) sb.append('/');
                sb.append(seg);
            }
        }
        return sb.toString();
    }
}
