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
        memCache = new LruCache<String, Bitmap>(Math.max(4096, maxKb)) {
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

    private String hashKey(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] b = md.digest(key.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(key.hashCode());
        }
    }

    public Bitmap getMem(String key) {
        return key == null ? null : memCache.get(key);
    }

    public Bitmap getDisk(String key) {
        if (key == null) return null;
        Bitmap m = memCache.get(key);
        if (m != null) return m;
        File f = new File(cacheDir, hashKey(key));
        if (!f.exists()) return null;
        try {
            f.setLastModified(System.currentTimeMillis());
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            if (bmp != null) memCache.put(key, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    public void put(String key, byte[] data) {
        if (key == null || data == null || data.length == 0) return;
        File f = new File(cacheDir, hashKey(key));
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
        } catch (Exception ignored) {}
        try {
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bmp != null) memCache.put(key, bmp);
        } catch (Throwable ignored) {}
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

    private void enforceLimitAsync() {
        new Thread(() -> {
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
        }).start();
    }
}
