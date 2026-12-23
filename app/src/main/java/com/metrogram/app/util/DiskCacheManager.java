package com.metrogram.app.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;

public class DiskCacheManager {
    public static final long MAX_CACHE_BYTES = 25L * 1024L * 1024L * 1024L; // 25 ГБ на устройство
    private static DiskCacheManager instance;
    private final File cacheDir;
    private final LruCache<String, Bitmap> memCache;

    private DiskCacheManager(Context ctx) {
        cacheDir = new File(ctx.getFilesDir(), "metro_media_cache");
        if (!cacheDir.exists()) cacheDir.mkdirs();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024) / 6;
        int capKb = (android.os.Build.VERSION.SDK_INT <= 22)
            ? Math.min(8192, Math.max(2048, maxKb / 2))
            : Math.min(24576, Math.max(4096, maxKb));
        memCache = new LruCache<String, Bitmap>(capKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public static synchronized DiskCacheManager get(Context ctx) {
        if (instance == null) instance = new DiskCacheManager(ctx.getApplicationContext());
        return instance;
    }

    public static String canonicalKey(String key) {
        if (key == null || key.isEmpty()) return null;
        if (key.contains("file_id=td_") || key.contains("id=td_")) {
            int uIdx = key.indexOf("&u=");
            if (uIdx < 0) return null;
            int valStart = uIdx + 3;
            int amp = key.indexOf('&', valStart);
            String uVal = (amp >= 0) ? key.substring(valStart, amp) : key.substring(valStart);
            if (uVal.isEmpty()) return null;
            String kindTag;
            if (key.startsWith("tgs_frame_")) kindTag = ":tgs";
            else if (key.startsWith("/avatar")) kindTag = ":av";
            else if (key.startsWith("/sticker_pack_thumb")) kindTag = ":spt";
            else if (key.startsWith("/sticker")) kindTag = ":st";
            else if (key.startsWith("/photo")) kindTag = key.contains("thumb=1") ? ":ph_th" : ":ph";
            else kindTag = key.contains("thumb=1") ? ":th" : ":other";
            return "v5:u:" + uVal + kindTag;
        }
        return "v5:" + key;
    }

    private String hashKey(String cKey) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] b = md.digest(cKey.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(cKey.hashCode());
        }
    }

    public Bitmap getMem(String key) {
        String ck = canonicalKey(key);
        return ck == null ? null : memCache.get(ck);
    }

    public void clearMemCache() {
        try { memCache.evictAll(); } catch (Throwable ignored) {}
    }

    public static Bitmap decodeFullSampled(byte[] data) {
        if (data == null || data.length == 0) return null;
        try {
            BitmapFactory.Options bo = new BitmapFactory.Options();
            bo.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bo);
            int max = Math.max(bo.outWidth, bo.outHeight);
            int sample = 1;
            int maxDim = (android.os.Build.VERSION.SDK_INT <= 22) ? 1280 : 2560;
            while (max / sample > maxDim) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = (android.os.Build.VERSION.SDK_INT <= 22) ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888;
            try {
                return BitmapFactory.decodeByteArray(data, 0, data.length, o);
            } catch (OutOfMemoryError oom) {
                o.inSampleSize = Math.max(2, sample * 2);
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeByteArray(data, 0, data.length, o);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    public Bitmap getFullDisk(String key) {
        String ck = canonicalKey(key);
        if (ck == null) return null;
        File f = new File(cacheDir, hashKey(ck));
        if (!f.exists()) return null;
        try {
            f.setLastModified(System.currentTimeMillis());
            BitmapFactory.Options bo = new BitmapFactory.Options();
            bo.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bo);
            int max = Math.max(bo.outWidth, bo.outHeight);
            int sample = 1;
            int maxDim = (android.os.Build.VERSION.SDK_INT <= 22) ? 1280 : 2560;
            while (max / sample > maxDim) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = (android.os.Build.VERSION.SDK_INT <= 22) ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888;
            try {
                return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            } catch (OutOfMemoryError oom) {
                o.inSampleSize = Math.max(2, sample * 2);
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    public void saveRawOnly(String key, byte[] data) {
        String ck = canonicalKey(key);
        if (ck == null || data == null || data.length == 0) return;
        File f = new File(cacheDir, hashKey(ck));
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
        } catch (Exception ignored) {}
        enforceLimitAsync();
    }

    public static Bitmap decodeSampled(byte[] data, int maxDim) {
        if (data == null || data.length == 0) return null;
        try {
            BitmapFactory.Options bo = new BitmapFactory.Options();
            bo.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bo);
            int max = Math.max(bo.outWidth, bo.outHeight);
            int sample = 1;
            while (max / sample > maxDim) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o);
        } catch (Throwable t) {
            return null;
        }
    }

    public Bitmap getDisk(String key) {
        String ck = canonicalKey(key);
        if (ck == null) return null;
        Bitmap m = memCache.get(ck);
        if (m != null) return m;
        File f = new File(cacheDir, hashKey(ck));
        if (!f.exists()) return null;
        try {
            f.setLastModified(System.currentTimeMillis());
            BitmapFactory.Options bo = new BitmapFactory.Options();
            bo.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bo);
            int max = Math.max(bo.outWidth, bo.outHeight);
            int sample = 1;
            int lim = (key.startsWith("/sticker_pack_thumb") || key.startsWith("/avatar")) ? 144 : (key.contains("thumb=1") ? 240 : 768);
            while (max / sample > lim) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (bmp != null) memCache.put(ck, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public void putMem(String key, Bitmap bmp) {
        String ck = canonicalKey(key);
        if (ck != null && bmp != null) memCache.put(ck, bmp);
    }

    public void put(String key, byte[] data) {
        put(key, data, 768);
    }

    public void put(String key, byte[] data, int maxDim) {
        String ck = canonicalKey(key);
        if (ck == null || data == null || data.length == 0) return;
        File f = new File(cacheDir, hashKey(ck));
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
        } catch (Exception ignored) {}
        Bitmap bmp = decodeSampled(data, maxDim);
        if (bmp != null) memCache.put(ck, bmp);
        enforceLimitAsync();
    }

    public long getTotalBytes() {
        long sum = 0;
        File[] files = cacheDir.listFiles();
        if (files != null) {
            for (File f : files) if (f.isFile()) sum += f.length();
        }
        return sum;
    }

    public int getFileCount() {
        File[] files = cacheDir.listFiles();
        return files == null ? 0 : files.length;
    }

    public void clearAll() {
        memCache.evictAll();
        File[] files = cacheDir.listFiles();
        if (files != null) {
            for (File f : files) if (f.isFile()) f.delete();
        }
    }

    private final java.util.concurrent.ExecutorService cleanupExec = java.util.concurrent.Executors.newSingleThreadExecutor();
    private int putCounter = 0;

    private void enforceLimitAsync() {
        if ((++putCounter % 25) != 0) return;
        cleanupExec.execute(() -> {
            long total = getTotalBytes();
            if (total <= MAX_CACHE_BYTES) return;
            File[] files = cacheDir.listFiles();
            if (files == null) return;
            Arrays.sort(files, new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    return Long.compare(a.lastModified(), b.lastModified());
                }
            });
            for (File f : files) {
                if (total <= MAX_CACHE_BYTES) break;
                long sz = f.length();
                if (f.delete()) total -= sz;
            }
        });
    }
}
