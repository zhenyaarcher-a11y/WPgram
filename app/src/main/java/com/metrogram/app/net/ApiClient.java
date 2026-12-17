package com.metrogram.app.net;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import com.metrogram.app.util.DiskCacheManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiClient {
    private static final String PREFS = "metrogram_net";
    private static final ExecutorService POOL = Executors.newFixedThreadPool(6);
    private static final ExecutorService IMG_POOL = Executors.newFixedThreadPool(6);
    private static final ExecutorService EXT_IMG_POOL = Executors.newFixedThreadPool(8);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface JsonCallback {
        void onResult(int code, JSONObject json, String error);
    }

    public interface ImageCallback {
        void onBitmap(Bitmap bmp);
    }

    public static String getServerUrl(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("server_url", "http://127.0.0.1:8080");
    }

    public static void setServerUrl(Context c, String url) {
        String u = url == null ? "" : url.trim();
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://" + u;
        if (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("server_url", u).apply();
    }

    private static String getCookie(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("sid_cookie", "");
    }

    private static void saveCookieIfPresent(Context c, HttpURLConnection conn) {
        Map<String, List<String>> hdrs = conn.getHeaderFields();
        if (hdrs == null) return;
        for (Map.Entry<String, List<String>> e : hdrs.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie")) {
                for (String val : e.getValue()) {
                    if (val != null && val.contains("metrogram_sid=")) {
                        String part = val.split(";")[0].trim();
                        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("sid_cookie", part).apply();
                    }
                }
            }
        }
    }

    public static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; }
    }

    public static void getJson(final Context ctx, final String pathAndQuery, final JsonCallback cb) {
        POOL.execute(() -> {
            int code = -1;
            String body = "";
            String err = null;
            try {
                String sep = pathAndQuery.contains("?") ? "&" : "?";
                URL url = new URL(getServerUrl(ctx) + pathAndQuery + sep + "_t=" + System.currentTimeMillis());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(7000);
                conn.setReadTimeout(20000);
                String ck = getCookie(ctx);
                if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
                conn.setRequestProperty("User-Agent", "MetrogramAndroid5/1.0");
                code = conn.getResponseCode();
                saveCookieIfPresent(ctx, conn);
                InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
                if (is != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    body = bos.toString("UTF-8");
                    is.close();
                }
                conn.disconnect();
            } catch (Exception ex) {
                err = ex.getMessage();
            }
            final int fCode = code;
            final String fErr = err;
            JSONObject obj = null;
            try {
                if (body != null) {
                    String tr = body.trim();
                    if (tr.startsWith("[")) {
                        JSONArray arr = new JSONArray(tr);
                        obj = new JSONObject();
                        obj.put("messages", arr);
                        obj.put("items", arr);
                    } else if (!tr.isEmpty()) {
                        obj = new JSONObject(tr);
                    }
                }
            } catch (Exception ignored) {}
            final JSONObject fObj = obj;
            MAIN.post(() -> {
                if (cb != null) cb.onResult(fCode, fObj, fErr);
            });
        });
    }

    public static void postJson(final Context ctx, final String pathAndQuery, final String rawJson, final JsonCallback cb) {
        POOL.execute(() -> {
            int code = -1;
            String body = "";
            String err = null;
            try {
                URL url = new URL((pathAndQuery.startsWith("http://") || pathAndQuery.startsWith("https://")) ? pathAndQuery : (getServerUrl(ctx) + pathAndQuery));
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(7000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                String ck = getCookie(ctx);
                if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
                byte[] out = rawJson.getBytes("UTF-8");
                conn.getOutputStream().write(out);
                code = conn.getResponseCode();
                saveCookieIfPresent(ctx, conn);
                InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
                if (is != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    body = bos.toString("UTF-8");
                    is.close();
                }
                conn.disconnect();
            } catch (Exception ex) {
                err = ex.getMessage();
            }
            final int fCode = code;
            final String fErr = err;
            JSONObject obj = null;
            try { if (body != null && !body.isEmpty()) obj = new JSONObject(body); } catch (Exception ignored) {}
            final JSONObject fObj = obj;
            MAIN.post(() -> { if (cb != null) cb.onResult(fCode, fObj, fErr); });
        });
    }

    public static void uploadBytes(final Context ctx, final String endpoint, final String fieldName, final String filename, final byte[] bytes, final JsonCallback cb) {
        POOL.execute(() -> {
            int code = -1;
            String err = null;
            String body = "";
            String boundary = "----MetrogramBoundary" + System.currentTimeMillis();
            try {
                URL url = new URL(getServerUrl(ctx) + endpoint);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(45000);
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
                String ck = getCookie(ctx);
                if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
                DataOutputStream dos = new DataOutputStream(conn.getOutputStream());
                dos.writeBytes("--" + boundary + "\r\n");
                dos.write(("Content-Disposition: form-data; name=\"" + fieldName + "\"; filename=\"" + filename + "\"\r\n\r\n").getBytes("UTF-8"));
                dos.write(bytes);
                dos.writeBytes("\r\n--" + boundary + "--\r\n");
                dos.flush();
                dos.close();
                code = conn.getResponseCode();
                InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
                if (is != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    body = bos.toString("UTF-8");
                    is.close();
                }
                conn.disconnect();
            } catch (Exception ex) {
                err = ex.getMessage();
            }
            final int fCode = code;
            final String fErr = err;
            JSONObject obj = null;
            try { if (body != null && !body.isEmpty()) obj = new JSONObject(body); } catch (Exception ignored) {}
            final JSONObject fObj = obj;
            MAIN.post(() -> { if (cb != null) cb.onResult(fCode, fObj, fErr); });
        });
    }

    public interface FileCallback {
        void onFile(java.io.File file);
    }

    public static void downloadToCache(final Context ctx, final String pathAndQuery, final String ext, final FileCallback cb) {
        POOL.execute(() -> {
            java.io.File outFile = null;
            java.io.File tmpFile = null;
            try {
                java.io.File dir = new java.io.File(ctx.getCacheDir(), "media_files");
                if (!dir.exists()) dir.mkdirs();
                String name = "v2_" + Integer.toHexString(pathAndQuery.hashCode()) + "_" + Math.abs(pathAndQuery.length()) + ext;
                java.io.File target = new java.io.File(dir, name);
                if (target.exists() && target.length() > 256) {
                    outFile = target;
                } else {
                    tmpFile = new java.io.File(dir, name + ".tmp");
                    URL url = new URL((pathAndQuery.startsWith("http://") || pathAndQuery.startsWith("https://")) ? pathAndQuery : (getServerUrl(ctx) + pathAndQuery));
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(300000);
                    if (!pathAndQuery.startsWith("http://") && !pathAndQuery.startsWith("https://")) {
                        String ck = getCookie(ctx);
                        if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
                    }
                    int code = conn.getResponseCode();
                    String ctype = conn.getContentType();
                    long expectedLen = conn.getContentLength();
                    if ((code == 200 || code == 206) && (ctype == null || !ctype.startsWith("text/"))) {
                        InputStream is = conn.getInputStream();
                        java.io.FileOutputStream fos = new java.io.FileOutputStream(tmpFile);
                        byte[] buf = new byte[16384];
                        long total = 0;
                        int n;
                        while ((n = is.read(buf)) > 0) {
                            fos.write(buf, 0, n);
                            total += n;
                        }
                        fos.flush();
                        fos.close();
                        is.close();
                        if (total > 0 && (expectedLen <= 0 || total >= expectedLen)) {
                            if (target.exists()) target.delete();
                            if (tmpFile.renameTo(target)) outFile = target;
                        }
                    }
                    conn.disconnect();
                }
            } catch (Exception ignored) {
                if (tmpFile != null && tmpFile.exists()) tmpFile.delete();
            }
            final java.io.File res = outFile;
            MAIN.post(() -> { if (cb != null) cb.onFile(res); });
        });
    }

    public static void loadFullImage(final Context ctx, final String pathAndQuery, final boolean saveDisk, final ImageCallback cb) {
        final boolean cacheOk = saveDisk && (!pathAndQuery.contains("file_id=td_") || pathAndQuery.contains("&u="));
        IMG_POOL.execute(() -> {
            Bitmap bmp = cacheOk ? DiskCacheManager.get(ctx).getFullDisk(pathAndQuery) : null;
            if (bmp == null) {
                try {
                    URL url = new URL((pathAndQuery.startsWith("http://") || pathAndQuery.startsWith("https://")) ? pathAndQuery : (getServerUrl(ctx) + pathAndQuery));
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(30000);
                    String ck = getCookie(ctx);
                    if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
                    if (conn.getResponseCode() == 200) {
                        InputStream is = conn.getInputStream();
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                        is.close();
                        byte[] raw = bos.toByteArray();
                        if (cacheOk) DiskCacheManager.get(ctx).saveRawOnly(pathAndQuery, raw);
                        bmp = DiskCacheManager.decodeFullSampled(raw);
                    }
                    conn.disconnect();
                } catch (Throwable ignored) {}
            }
            final Bitmap res = bmp;
            MAIN.post(() -> { if (cb != null) cb.onBitmap(res); });
        });
    }

    public static void loadImage(final Context ctx, final String pathAndQuery, final boolean useCache, final ImageCallback cb) {
        final boolean cacheOk = useCache && (!pathAndQuery.contains("file_id=td_") || pathAndQuery.contains("&u="));
        if (cacheOk) {
            Bitmap mem = DiskCacheManager.get(ctx).getMem(pathAndQuery);
            if (mem != null) {
                if (cb != null) cb.onBitmap(mem);
                return;
            }
        }
        final boolean isExt = pathAndQuery.startsWith("http://") || pathAndQuery.startsWith("https://");
        (isExt ? EXT_IMG_POOL : IMG_POOL).execute(() -> {
            Bitmap bmp = cacheOk ? DiskCacheManager.get(ctx).getDisk(pathAndQuery) : null;
            if (bmp == null) {
                String[] tryUrls = isExt && pathAndQuery.startsWith("https://cdn.jsdelivr.net/npm/emoji-datasource-apple@15.0.0/")
                    ? new String[]{
                        pathAndQuery,
                        pathAndQuery.replace("https://cdn.jsdelivr.net/npm/emoji-datasource-apple@15.0.0/", "https://cdnjs.cloudflare.com/ajax/libs/emoji-datasource-apple/15.0.0/")
                    }
                    : new String[]{ isExt ? pathAndQuery : (getServerUrl(ctx) + pathAndQuery) };
                for (String uStr : tryUrls) {
                    if (bmp != null) break;
                    try {
                        URL url = new URL(uStr);
                        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                        if (isExt && conn instanceof javax.net.ssl.HttpsURLConnection) {
                            try {
                                javax.net.ssl.SSLContext sc = javax.net.ssl.SSLContext.getInstance("TLSv1.2");
                                sc.init(null, new javax.net.ssl.TrustManager[]{ new javax.net.ssl.X509TrustManager() {
                                    @Override public void checkClientTrusted(java.security.cert.X509Certificate[] c, String a) {}
                                    @Override public void checkServerTrusted(java.security.cert.X509Certificate[] c, String a) {}
                                    @Override public java.security.cert.X509Certificate[] getAcceptedIssuers() { return new java.security.cert.X509Certificate[0]; }
                                }}, new java.security.SecureRandom());
                                ((javax.net.ssl.HttpsURLConnection) conn).setSSLSocketFactory(sc.getSocketFactory());
                            } catch (Throwable ignored) {}
                        }
                        conn.setConnectTimeout(isExt ? 3500 : 6000);
                        conn.setReadTimeout(isExt ? 5000 : 25000);
                        if (!isExt) {
                            String ck = getCookie(ctx);
                            if (!ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
                        }
                        if (conn.getResponseCode() == 200) {
                            InputStream is = conn.getInputStream();
                            ByteArrayOutputStream bos = new ByteArrayOutputStream();
                            byte[] buf = new byte[4096];
                            int n;
                            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                            is.close();
                            byte[] raw = bos.toByteArray();
                            int maxDim = (isExt || pathAndQuery.startsWith("/sticker_pack_thumb") || pathAndQuery.startsWith("/avatar")) ? 144 : (pathAndQuery.contains("thumb=1") ? 240 : 768);
                            if (cacheOk) {
                                DiskCacheManager.get(ctx).put(pathAndQuery, raw, maxDim);
                                bmp = DiskCacheManager.get(ctx).getMem(pathAndQuery);
                            }
                            if (bmp == null) {
                                bmp = DiskCacheManager.decodeSampled(raw, maxDim);
                            }
                        }
                        conn.disconnect();
                    } catch (Throwable ignored) {}
                }
            }
            final Bitmap res = bmp;
            MAIN.post(() -> { if (cb != null) cb.onBitmap(res); });
        });
    }
}
