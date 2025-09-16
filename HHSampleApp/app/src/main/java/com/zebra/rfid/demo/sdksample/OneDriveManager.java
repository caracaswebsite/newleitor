package com.zebra.rfid.demo.sdksample;

import android.content.Context;
import android.os.AsyncTask;
import android.util.Log;
import android.provider.MediaStore;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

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

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;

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
                    // Primeiro testa acesso b��sico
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
     * Testa conexão para URL HTTP externa (GET simples)
     */
    public static void testExternalConnection(String urlStr, OneDriveCallback callback) {
        new AsyncTask<Void, Void, String>() {
            private boolean success = false;
            @Override
            protected String doInBackground(Void... voids) {
                try {
                    URL url = new URL(urlStr);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    int code = conn.getResponseCode();
                    if (code == 200 || code == 404) {
                        success = true;
                        return "✅ Acesso HTTP OK (" + code + ")";
                    }
                    return "❌ HTTP erro " + code + ": " + readError(conn);
                } catch (Exception e) {
                    return "❌ Erro HTTP: " + e.getMessage();
                }
            }
            @Override
            protected void onPostExecute(String result) {
                if (success) callback.onSuccess(result); else callback.onError(result);
            }
        }.execute();
    }

    /**
     * Salva dados RFID no OneDrive ou URL externa
     */
    public static void saveRFIDData(Context context, String chipId, OneDriveCallback callback) {
        String sHost = ConfigurationActivity.getSftpHost(context);
        int sPort = ConfigurationActivity.getSftpPort(context);
        String sUser = ConfigurationActivity.getSftpUser(context);
        String sPass = ConfigurationActivity.getSftpPassword(context);
        String sRemote = ConfigurationActivity.getSftpRemotePath(context);

        boolean usingSftp = sHost != null && !sHost.trim().isEmpty() && sRemote != null && !sRemote.trim().isEmpty();
        if (!usingSftp) {
            callback.onError("SFTP não configurado. Abra CONFIG e preencha os dados.");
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
                    String res = sftpAppendLine(sHost, sPort, sUser, sPass, sRemote, csvLine);
                    if (res.startsWith("RFID salvo")) {
                        boolean verified = sftpVerifyContains(sHost, sPort, sUser, sPass, sRemote, csvLine);
                        success = verified;
                        return verified ? res : "Erro SFTP: verificação falhou (linha não encontrada)";
                    }
                    success = false;
                    return res;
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
                    String correctedPath = formatOneDrivePath(filePath);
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

                    try (DataOutputStream os = new DataOutputStream(connection.getOutputStream())) {
                        os.write(content.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                    }

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "Upload Response Code: " + responseCode);

                    if (responseCode == 200 || responseCode == 201 || responseCode == 204) {
                        success = true;
                        return "RFID " + chipId + " salvo com sucesso!";
                    } else {
                        String errorDetails = readError(connection);
                        String errorMsg;
                        switch (responseCode) {
                            case 400:
                                errorMsg = "Erro 400: Requisição inválida. Caminho incorreto ou caracteres inválidos.";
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

            private String uploadFileByItem(String token, DriveItemRef ref, String content) {
                try {
                    String finalUrl = ONEDRIVE_API_BASE + "/drives/" + ref.driveId + "/items/" + ref.itemId + "/content";
                    URL url = new URL(finalUrl);
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("PUT");
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                    connection.setRequestProperty("Content-Type", "text/plain; charset=UTF-8");
                    connection.setDoOutput(true);

                    Log.d(TAG, "Uploading to item URL: " + finalUrl);

                    try (DataOutputStream os = new DataOutputStream(connection.getOutputStream())) {
                        os.write(content.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                    }

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "Upload by item Response Code: " + responseCode);

                    if (responseCode == 200 || responseCode == 201 || responseCode == 204) {
                        success = true;
                        return "RFID " + chipId + " salvo com sucesso!";
                    } else {
                        String errorDetails = readError(connection);
                        Log.e(TAG, "Upload by item error - Code: " + responseCode + ", Details: " + errorDetails);
                        return "Erro " + responseCode + ": " + errorDetails;
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao fazer upload por itemId", e);
                    return "Erro no upload: " + e.getMessage();
                }
            }

            private String getFileContentByItem(String token, DriveItemRef ref) {
                try {
                    String finalUrl = ONEDRIVE_API_BASE + "/drives/" + ref.driveId + "/items/" + ref.itemId + "/content";
                    URL url = new URL(finalUrl);
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setRequestProperty("Authorization", "Bearer " + token);

                    int responseCode = connection.getResponseCode();
                    Log.d(TAG, "Get content by item response: " + responseCode);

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
                        return "";
                    } else {
                        Log.w(TAG, "Erro ao obter conteúdo por item: " + responseCode + " - " + readError(connection));
                        return "";
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao obter conteúdo por itemId", e);
                    return "";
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
    private static class DriveItemRef {
        String driveId;
        String itemId;
        String name;
    }

    private static boolean isSharingUrl(String p) {
        if (p == null) return false;
        String s = p.trim();
        String low = s.toLowerCase(Locale.ROOT);
        if (!(low.startsWith("http://") || low.startsWith("https://"))) return false;
        try {
            java.net.URI uri = new java.net.URI(s);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            return host.endsWith("1drv.ms") || host.contains("onedrive.live.com") || host.contains("sharepoint.com");
        } catch (Exception e) {
            return false;
        }
    }

    private static DriveItemRef resolveSharedDriveItem(String token, String sharingUrl) {
        try {
            String base64 = Base64.encodeToString(sharingUrl.getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            String shareId = "u!" + base64;
            String finalUrl = ONEDRIVE_API_BASE + "/shares/" + shareId + "/driveItem";
            URL url = new URL(finalUrl);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json");

            int responseCode = connection.getResponseCode();
            if (responseCode == 200) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();
                JSONObject json = new JSONObject(sb.toString());
                JSONObject parent = json.getJSONObject("parentReference");
                DriveItemRef ref = new DriveItemRef();
                ref.driveId = parent.getString("driveId");
                ref.itemId = json.getString("id");
                ref.name = json.optString("name", "");
                Log.d(TAG, "Shared link resolved: drive=" + ref.driveId + " item=" + ref.itemId + " name=" + ref.name);
                return ref;
            } else {
                Log.e(TAG, "Erro ao resolver link compartilhado: " + responseCode + " - " + readError(connection));
                return null;
            }
        } catch (Exception e) {
            Log.e(TAG, "Exceção ao resolver link compartilhado", e);
            return null;
        }
    }

    public static void testSftpConnection(String host, String portStr, String user, String pass, String remotePath, OneDriveCallback cb) {
        new AsyncTask<Void, Void, String>() {
            boolean ok = false;
            @Override
            protected String doInBackground(Void... voids) {
                Session session = null; ChannelSftp sftp = null;
                try {
                    int port = 22;
                    try { port = Integer.parseInt(portStr); } catch (Exception ignored) {}
                    session = new JSch().getSession(user, host, port);
                    session.setPassword(pass);
                    java.util.Properties config = new java.util.Properties();
                    config.put("StrictHostKeyChecking", "no");
                    session.setConfig(config);
                    session.connect(10000);
                    sftp = (ChannelSftp) session.openChannel("sftp");
                    sftp.connect(10000);
                    // teste de escrita leve em arquivo temporário no mesmo diretório
                    String dir = remotePath.contains("/") ? remotePath.substring(0, remotePath.lastIndexOf('/')) : ".";
                    String tmp = (dir.endsWith("/") ? dir : dir + "/") + ".rfid_write_test.tmp";
                    java.io.ByteArrayInputStream bais = new java.io.ByteArrayInputStream("ok".getBytes(StandardCharsets.UTF_8));
                    try { sftp.put(bais, tmp, ChannelSftp.OVERWRITE); ok = true; sftp.rm(tmp); }
                    catch (Exception ex) { return "❌ Sem permissão de escrita no diretório: " + dir + " (" + ex.getMessage() + ")"; }
                    return "✅ SFTP OK";
                } catch (Exception e) {
                    return "❌ SFTP erro: " + e.getMessage();
                } finally {
                    try { if (sftp != null) sftp.disconnect(); } catch (Exception ignore) {}
                    try { if (session != null) session.disconnect(); } catch (Exception ignore) {}
                }
            }
            @Override
            protected void onPostExecute(String r) { if (ok) cb.onSuccess(r); else cb.onError(r); }
        }.execute();
    }

    private static String sftpAppendLine(String host, int port, String user, String pass, String remotePath, String line) {
        Session session = null; ChannelSftp sftp = null;
        try {
            JSch jsch = new JSch();
            session = jsch.getSession(user, host, port);
            session.setPassword(pass);
            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            session.connect(10000);
            sftp = (ChannelSftp) session.openChannel("sftp");
            sftp.connect(10000);

            // garantir que diretório existe (sem criar se negar permissão)
            String dir = remotePath.contains("/") ? remotePath.substring(0, remotePath.lastIndexOf('/')) : ".";
            try { sftp.cd(dir); } catch (Exception e) { return "Erro SFTP: Sem permissão no diretório '" + dir + "'"; }

            // tentar append; se falhar, tentar overwrite
            java.io.ByteArrayInputStream bais = new java.io.ByteArrayInputStream(line.getBytes(StandardCharsets.UTF_8));
            try {
                sftp.put(bais, remotePath, ChannelSftp.APPEND);
            } catch (Exception ex) {
                java.io.ByteArrayInputStream bais2 = new java.io.ByteArrayInputStream(line.getBytes(StandardCharsets.UTF_8));
                try { sftp.put(bais2, remotePath, ChannelSftp.OVERWRITE); }
                catch (Exception ex2) { return "Erro SFTP: " + ex2.getMessage(); }
            }
            return "RFID salvo com sucesso!";
        } catch (Exception e) {
            return "Erro SFTP: " + e.getMessage();
        } finally {
            try { if (sftp != null) sftp.disconnect(); } catch (Exception ignore) {}
            try { if (session != null) session.disconnect(); } catch (Exception ignore) {}
        }
    }

    public static void downloadSftpToDownloads(Context context, OneDriveCallback cb) {
        new AsyncTask<Void, Void, String>() {
            boolean ok = false;
            @Override
            protected String doInBackground(Void... voids) {
                String host = ConfigurationActivity.getSftpHost(context);
                int port = ConfigurationActivity.getSftpPort(context);
                String user = ConfigurationActivity.getSftpUser(context);
                String pass = ConfigurationActivity.getSftpPassword(context);
                String remote = ConfigurationActivity.getSftpRemotePath(context);
                if (host == null || host.isEmpty() || remote == null || remote.isEmpty()) return "SFTP não configurado";
                Session session = null; ChannelSftp sftp = null;
                try {
                    JSch jsch = new JSch();
                    session = jsch.getSession(user, host, port);
                    session.setPassword(pass);
                    java.util.Properties config = new java.util.Properties();
                    config.put("StrictHostKeyChecking", "no");
                    session.setConfig(config);
                    session.connect(10000);
                    sftp = (ChannelSftp) session.openChannel("sftp");
                    sftp.connect(10000);
                    java.io.InputStream is = sftp.get(remote);
                    byte[] data = readAllBytes(is);
                    is.close();
                    String filename = remote.contains("/") ? remote.substring(remote.lastIndexOf('/') + 1) : remote;
                    String path = saveToDownloads(context, filename, data);
                    ok = path != null;
                    return ok ? "Arquivo salvo em Downloads: " + filename : "Falha ao salvar em Downloads";
                } catch (Exception e) {
                    return "Erro ao baixar: " + e.getMessage();
                } finally {
                    try { if (sftp != null) sftp.disconnect(); } catch (Exception ignore) {}
                    try { if (session != null) session.disconnect(); } catch (Exception ignore) {}
                }
            }
            @Override
            protected void onPostExecute(String r) { if (ok) cb.onSuccess(r); else cb.onError(r); }
        }.execute();
    }

    private static byte[] readAllBytes(java.io.InputStream is) throws java.io.IOException {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    private static String saveToDownloads(Context ctx, String filename, byte[] data) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, filename);
                values.put(MediaStore.Downloads.MIME_TYPE, "text/plain");
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                Uri collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                Uri item = ctx.getContentResolver().insert(collection, values);
                if (item == null) return null;
                try (java.io.OutputStream os = ctx.getContentResolver().openOutputStream(item)) {
                    os.write(data);
                }
                values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0);
                ctx.getContentResolver().update(item, values, null, null);
                return item.toString();
            } else {
                java.io.File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!dir.exists()) dir.mkdirs();
                java.io.File f = new java.io.File(dir, filename);
                try (java.io.FileOutputStream fos = new java.io.FileOutputStream(f)) { fos.write(data); }
                return f.getAbsolutePath();
            }
        } catch (Exception e) { return null; }
    }

    private static String readError(HttpURLConnection connection) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();
            return response.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean isExternalHttpUrl(String p) {
        if (p == null) return false;
        String low = p.trim().toLowerCase(Locale.ROOT);
        if (!(low.startsWith("http://") || low.startsWith("https://"))) return false;
        return !(low.contains("graph.microsoft.com") || low.contains("1drv.ms") || low.contains("onedrive.live.com") || low.contains("sharepoint.com"));
    }

    private static String getExternalContent(String urlStr) {
        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int code = conn.getResponseCode();
            if (code == 200) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line).append('\n');
                reader.close();
                return sb.toString();
            } else if (code == 404) {
                return "";
            } else {
                Log.w(TAG, "GET externo falhou: " + code + " - " + readError(conn));
                return "";
            }
        } catch (Exception e) {
            Log.e(TAG, "Erro GET externo", e);
            return "";
        }
    }

    private static String uploadExternalFile(String urlStr, String content) {
        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("PUT");
            conn.setRequestProperty("Content-Type", "text/plain; charset=UTF-8");
            conn.setDoOutput(true);
            try (DataOutputStream os = new DataOutputStream(conn.getOutputStream())) {
                os.write(content.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            int code = conn.getResponseCode();
            Log.d(TAG, "Upload externo code: " + code);
            if (code == 200 || code == 201 || code == 204) {
                return "RFID salvo com sucesso!";
            }
            return "Erro " + code + ": " + readError(conn);
        } catch (Exception e) {
            Log.e(TAG, "Erro upload externo", e);
            return "Erro no upload: " + e.getMessage();
        }
    }

    private static String uploadExternalAppend(String urlStr, String line) {
        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            conn.setDoOutput(true);
            String body = "line=" + URLEncoder.encode(line, "UTF-8");
            try (DataOutputStream os = new DataOutputStream(conn.getOutputStream())) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
            int code = conn.getResponseCode();
            Log.d(TAG, "Append externo code: " + code);
            if (code == 200 || code == 201 || code == 204) {
                return "RFID salvo com sucesso!";
            }
            return "Erro " + code + ": " + readError(conn);
        } catch (Exception e) {
            Log.e(TAG, "Erro append externo", e);
            return "Erro no upload: " + e.getMessage();
        }
    }

    private static boolean verifyExternalAppend(String urlStr, String line) {
        String content = getExternalContent(urlStr);
        return content != null && content.contains(line.trim());
    }

    private static boolean sftpVerifyContains(String host, int port, String user, String pass, String remotePath, String line) {
        Session session = null; ChannelSftp sftp = null;
        try {
            JSch jsch = new JSch();
            session = jsch.getSession(user, host, port);
            session.setPassword(pass);
            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            session.connect(10000);
            sftp = (ChannelSftp) session.openChannel("sftp");
            sftp.connect(10000);
            java.io.InputStream is = sftp.get(remotePath);
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String l; while ((l = br.readLine()) != null) { sb.append(l).append('\n'); }
            br.close();
            return sb.toString().contains(line.trim());
        } catch (Exception e) {
            return false;
        } finally {
            try { if (sftp != null) sftp.disconnect(); } catch (Exception ignore) {}
            try { if (session != null) session.disconnect(); } catch (Exception ignore) {}
        }
    }

    public static void uploadPhotoBytes(Context context, byte[] jpeg, String remoteDir, String fileName, OneDriveCallback cb) {
        String host = ConfigurationActivity.getSftpHost(context);
        int port = ConfigurationActivity.getSftpPort(context);
        String user = ConfigurationActivity.getSftpUser(context);
        String pass = ConfigurationActivity.getSftpPassword(context);
        if (host == null || host.isEmpty() || remoteDir == null || remoteDir.isEmpty() || fileName == null || fileName.isEmpty()) {
            cb.onError("SFTP não configurado para fotos");
            return;
        }
        new AsyncTask<Void, Void, String>() {
            boolean ok = false;
            @Override
            protected String doInBackground(Void... voids) {
                Session session = null; ChannelSftp sftp = null;
                try {
                    JSch jsch = new JSch();
                    session = jsch.getSession(user, host, port);
                    session.setPassword(pass);
                    java.util.Properties config = new java.util.Properties();
                    config.put("StrictHostKeyChecking", "no");
                    session.setConfig(config);
                    session.connect(10000);
                    sftp = (ChannelSftp) session.openChannel("sftp");
                    sftp.connect(10000);

                    ensureDirRecursive(sftp, remoteDir);
                    String remotePath = (remoteDir.endsWith("/") ? remoteDir : remoteDir + "/") + fileName;
                    java.io.ByteArrayInputStream bais = new java.io.ByteArrayInputStream(jpeg);
                    sftp.put(bais, remotePath, ChannelSftp.OVERWRITE);
                    ok = true;
                    return "Foto enviada: " + fileName;
                } catch (Exception e) {
                    return "Erro upload foto: " + e.getMessage();
                } finally {
                    try { if (sftp != null) sftp.disconnect(); } catch (Exception ignore) {}
                    try { if (session != null) session.disconnect(); } catch (Exception ignore) {}
                }
            }
            @Override
            protected void onPostExecute(String r) { if (ok) cb.onSuccess(r); else cb.onError(r); }
        }.execute();
    }

    private static void ensureDirRecursive(ChannelSftp sftp, String dir) throws Exception {
        if (dir == null || dir.isEmpty()) return;
        String[] parts = dir.split("/");
        String path = "";
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            path += "/" + p;
            try { sftp.cd(path); }
            catch (Exception e) { try { sftp.mkdir(path); } catch (Exception ex) { throw ex; } }
        }
    }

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
