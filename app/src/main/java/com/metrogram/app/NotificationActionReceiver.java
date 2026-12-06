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
            MetrogramNotifyService.cancelChatNotification(context, cidStr);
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
            } else {
                Intent openIt = new Intent(context, ChatActivity.class);
                openIt.putExtra("cid", cidStr);
                String t = intent.getStringExtra("title");
                String tp = intent.getStringExtra("type");
                if (t != null) openIt.putExtra("title", t);
                if (tp != null) openIt.putExtra("type", tp);
                openIt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                try { context.startActivity(openIt); } catch (Exception ignored) {}
            }
        } else if (ACTION_MARK_READ.equals(action)) {
            MetrogramNotifyService.cancelChatNotification(context, cidStr);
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
