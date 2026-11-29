package com.metrogram.app;

import android.app.NotificationManager;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import com.metrogram.app.net.TdLibEngine;

public class NotificationActionReceiver extends BroadcastReceiver {
    public static final String ACTION_REPLY = "com.metrogram.app.ACTION_REPLY";
    public static final String ACTION_MARK_READ = "com.metrogram.app.ACTION_MARK_READ";
    public static final String KEY_TEXT_REPLY = "key_text_reply";

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (intent == null) return;
        final String action = intent.getAction();
        final String cidStr = intent.getStringExtra("cid");
        if (cidStr == null || cidStr.isEmpty()) return;
        long parsedCid = 0;
        try { parsedCid = Long.parseLong(cidStr); } catch (Exception ignored) {}
        final long chatId = parsedCid;
        if (chatId == 0) return;

        final NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (ACTION_REPLY.equals(action)) {
            Bundle remoteInput = RemoteInput.getResultsFromIntent(intent);
            final String replyText = remoteInput != null && remoteInput.getCharSequence(KEY_TEXT_REPLY) != null
                ? remoteInput.getCharSequence(KEY_TEXT_REPLY).toString().trim() : "";
            if (nm != null) nm.cancel(cidStr.hashCode());
            if (!replyText.isEmpty()) {
                final PendingResult pr = goAsync();
                new Thread(() -> {
                    try {
                        TdLibEngine td = TdLibEngine.get(context.getApplicationContext().getFilesDir());
                        td.markChatAsRead(chatId);
                        td.sendText(chatId, replyText, 0);
                    } catch (Exception ignored) {
                    } finally {
                        pr.finish();
                    }
                }).start();
            }
        } else if (ACTION_MARK_READ.equals(action)) {
            if (nm != null) nm.cancel(cidStr.hashCode());
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try {
                    TdLibEngine td = TdLibEngine.get(context.getApplicationContext().getFilesDir());
                    td.markChatAsRead(chatId);
                } catch (Exception ignored) {
                } finally {
                    pr.finish();
                }
            }).start();
        }
    }
}
