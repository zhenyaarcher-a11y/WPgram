package com.metrogram.app.net;

import android.content.Context;

public class LocalServerManager {
    private static volatile boolean started = false;
    private static volatile boolean ready = false;
    private static volatile String lastError = null;

    public static boolean isReady() { return ready; }
    public static String getLastError() { return lastError; }

    public static synchronized void ensureStarted(final Context ctx) {
        if (started) return;
        started = true;
        new Thread(() -> {
            try {
                JavaLocalServer.start(ctx.getApplicationContext().getFilesDir(), 8080);
                ready = true;
            } catch (Throwable t) {
                lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            }
        }).start();
    }
}
