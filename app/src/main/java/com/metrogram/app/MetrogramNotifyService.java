package com.metrogram.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.app.AlarmManager;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.SystemClock;
import com.metrogram.app.net.LocalServerManager;
import com.metrogram.app.net.TdLibEngine;
import com.metrogram.app.util.WpSoundHelper;

public class MetrogramNotifyService extends Service {
    private static final String CH_WP = "metrogram_wp_silent_v2";
    private static final String CH_SYS = "metrogram_sys_sound_v2";
    private static final String CH_BG = "wpgram_bg_service";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        LocalServerManager.ensureStarted(this);
        startBgForeground();
        TdLibEngine td = TdLibEngine.get(getApplicationContext().getFilesDir());
        td.setReadListener(chatId -> cancelChatNotification(this, String.valueOf(chatId)));
        td.setNotifyListener((chatId, title, text, type, srvMuted, isMention) -> {
            if (ChatActivity.activeChatId == chatId) return;
            String cid = String.valueOf(chatId);
            if (srvMuted) WpSoundHelper.setChatMutedLocal(this, cid, true);
            boolean muted = srvMuted || WpSoundHelper.isChatMutedLocal(this, cid);
            boolean allowByMention = isMention && WpSoundHelper.isNotifyOnMentionInMuted(this);
            if ((!muted || allowByMention) && WpSoundHelper.isNotificationsEnabled(this)) {
                showNotification(cid, title, text != null && !text.isEmpty() ? text : "Новое сообщение", type);
            }
        });
        return START_STICKY;
    }

    private void startBgForeground() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CH_BG, "WPgram Фоновая работа", NotificationManager.IMPORTANCE_MIN);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }
            Notification n = new Notification.Builder(this, CH_BG)
                .setContentTitle("WPgram")
                .setContentText("Ожидание новых сообщений")
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setGroup("wpgram_group_bg")
                .setOngoing(true)
                .build();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(9001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(9001, n);
            }
        }
    }

    private void showNotification(String cid, String title, String text, String type) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        String soundKey = WpSoundHelper.getSelectedSound(this);
        boolean useSys = "system".equals(soundKey);
        String chId = useSys ? CH_SYS : CH_WP;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(chId, useSys ? "WPgram (System)" : "WPgram", NotificationManager.IMPORTANCE_HIGH);
            if (!useSys) ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        Intent it = new Intent(this, ChatActivity.class);
        it.putExtra("cid", cid);
        it.putExtra("title", title);
        it.putExtra("type", type);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = Build.VERSION.SDK_INT >= 23 ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pi = PendingIntent.getActivity(this, cid.hashCode(), it, flags);

        int replyFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) replyFlags |= PendingIntent.FLAG_MUTABLE;
        Intent replyIt = new Intent(this, NotificationActionReceiver.class);
        replyIt.setAction(NotificationActionReceiver.ACTION_REPLY);
        replyIt.putExtra("cid", cid);
        PendingIntent replyPi = PendingIntent.getBroadcast(this, cid.hashCode() + 1, replyIt, replyFlags);
        android.app.RemoteInput ri = new android.app.RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
            .setLabel("Ответить...")
            .build();
        Notification.Action replyAction = new Notification.Action.Builder(
            android.R.drawable.ic_menu_send, "Ответить", replyPi)
            .addRemoteInput(ri)
            .build();

        Intent readIt = new Intent(this, NotificationActionReceiver.class);
        readIt.setAction(NotificationActionReceiver.ACTION_MARK_READ);
        readIt.putExtra("cid", cid);
        PendingIntent readPi = PendingIntent.getBroadcast(this, cid.hashCode() + 2, readIt, flags);
        Notification.Action readAction = new Notification.Action.Builder(
            android.R.drawable.ic_menu_view, "Прочитано", readPi)
            .build();

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, chId)
            : new Notification.Builder(this);
        b.setContentTitle(title)
         .setContentText(text)
         .setStyle(new Notification.BigTextStyle().bigText(text))
         .setSmallIcon(android.R.drawable.stat_notify_chat)
         .setGroup("wpgram_group_msg_" + cid)
         .setAutoCancel(true)
         .setContentIntent(pi)
         .addAction(replyAction)
         .addAction(readAction);
        if (!useSys) b.setSound(null);
        int notifId = cid.hashCode();
        if (notifId == 9001 || notifId == 9002) notifId += 100;
        nm.notify(notifId, b.build());
        if (!useSys && !"silent".equals(soundKey)) {
            WpSoundHelper.playSelectedSound(this);
        }
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        try {
            Intent restart = new Intent(getApplicationContext(), MetrogramNotifyService.class);
            int flags = Build.VERSION.SDK_INT >= 23 ? (PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_ONE_SHOT;
            PendingIntent pi = PendingIntent.getService(getApplicationContext(), 1001, restart, flags);
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null) am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 1200, pi);
        } catch (Exception ignored) {}
        super.onTaskRemoved(rootIntent);
    }

    public static void cancelChatNotification(android.content.Context ctx, String cid) {
        if (ctx == null || cid == null || cid.isEmpty()) return;
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            int notifId = cid.hashCode();
            if (notifId == 9001 || notifId == 9002) notifId += 100;
            nm.cancel(notifId);
        } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
