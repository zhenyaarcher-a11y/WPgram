package com.metrogram.app;

import com.metrogram.app.util.Strings;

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
import java.util.LinkedHashMap;
import java.util.Map;

public class MetrogramNotifyService extends Service {
    private static final String CH_WP = "metrogram_wp_silent_v2";
    private static final String CH_SYS = "metrogram_sys_sound_v2";
    private static final String CH_BG = "wpgram_bg_service";
    private static final String MSG_GROUP = "wpgram_messages_group";
    private static final int BG_NOTIF_ID = 9001;
    private static final int SUMMARY_NOTIF_ID = 9003;

    private static final Map<String, String> ACTIVE_MSGS = new LinkedHashMap<>();

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        TdLibEngine.isEnglish = Strings.isEn(this);
        LocalServerManager.ensureStarted(this);
        startBgForeground();
        TdLibEngine td = TdLibEngine.get(getApplicationContext().getFilesDir());
        td.setReadListener(chatId -> cancelChatNotification(this, String.valueOf(chatId)));
        td.setNotifyListener((chatId, title, text, type, srvMuted, isMention) -> {
            if (ChatActivity.activeChatId == chatId) return;
            String cid = String.valueOf(chatId);
            WpSoundHelper.setChatMutedLocal(this, cid, srvMuted);
            boolean muted = srvMuted;
            boolean allowByMention = isMention && WpSoundHelper.isNotifyOnMentionInMuted(this);
            if ((!muted || allowByMention) && WpSoundHelper.isNotificationsEnabled(this)) {
                showNotification(cid, title, text != null && !text.isEmpty() ? text : (Strings.isEn(this) ? "New message" : "Новое сообщение"), type);
            }
        });
        return START_STICKY;
    }

    private void startBgForeground() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CH_BG, (Strings.isEn(this) ? "WPgram Background Service" : "WPgram Фоновая работа"), NotificationManager.IMPORTANCE_MIN);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }
            Notification n = new Notification.Builder(this, CH_BG)
                .setContentTitle("WPgram")
                .setContentText((Strings.isEn(this) ? "Waiting for new messages" : "Ожидание новых сообщений"))
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setGroup("wpgram_bg_isolated")
                .setOngoing(true)
                .build();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(BG_NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(BG_NOTIF_ID, n);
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
            NotificationChannel ch = new NotificationChannel(chId, useSys ? (Strings.isEn(this) ? "Messages (System sound)" : "Сообщения (Системный звук)") : (Strings.isEn(this) ? "Messages" : "Сообщения"), NotificationManager.IMPORTANCE_HIGH);
            if (!useSys) ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }
        Intent mainIt = new Intent(this, MainActivity.class);
        mainIt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent it = new Intent(this, ChatActivity.class);
        it.putExtra("cid", cid);
        it.putExtra("title", title);
        it.putExtra("type", type);
        it.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = Build.VERSION.SDK_INT >= 23 ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pi = PendingIntent.getActivities(this, cid.hashCode(), new Intent[]{ mainIt, it }, flags);

        Notification.Action replyAction;
        if (Build.VERSION.SDK_INT >= 24) {
            int replyFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) replyFlags |= PendingIntent.FLAG_MUTABLE;
            Intent replyIt = new Intent(this, NotificationActionReceiver.class);
            replyIt.setAction(NotificationActionReceiver.ACTION_REPLY);
            replyIt.putExtra("cid", cid);
            replyIt.putExtra("title", title);
            replyIt.putExtra("type", type);
            PendingIntent replyPi = PendingIntent.getBroadcast(this, cid.hashCode() + 1, replyIt, replyFlags);
            android.app.RemoteInput ri = new android.app.RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
                .setLabel((Strings.isEn(this) ? "Reply..." : "Ответить..."))
                .build();
            replyAction = new Notification.Action.Builder(
                android.R.drawable.ic_menu_send, (Strings.isEn(this) ? "Reply" : "Ответить"), replyPi)
                .addRemoteInput(ri)
                .build();
        } else {
            PendingIntent replyActPi = PendingIntent.getActivity(this, cid.hashCode() + 1, it, flags);
            replyAction = new Notification.Action.Builder(
                android.R.drawable.ic_menu_send, (Strings.isEn(this) ? "Reply" : "Ответить"), replyActPi)
                .build();
        }

        Intent readIt = new Intent(this, NotificationActionReceiver.class);
        readIt.setAction(NotificationActionReceiver.ACTION_MARK_READ);
        readIt.putExtra("cid", cid);
        PendingIntent readPi = PendingIntent.getBroadcast(this, cid.hashCode() + 2, readIt, flags);
        Notification.Action readAction = new Notification.Action.Builder(
            android.R.drawable.ic_menu_view, (Strings.isEn(this) ? "Mark as read" : "Прочитано"), readPi)
            .build();

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, chId)
            : new Notification.Builder(this);
        b.setContentTitle(title)
         .setContentText(text)
         .setStyle(new Notification.BigTextStyle().bigText(text))
         .setSmallIcon(android.R.drawable.stat_notify_chat)
         .setAutoCancel(true)
         .setContentIntent(pi)
         .addAction(replyAction)
         .addAction(readAction);
        if (Build.VERSION.SDK_INT >= 24) b.setGroup(MSG_GROUP);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH);
        if (!useSys) b.setSound(null);
        int notifId = notifIdFor(cid);
        nm.notify(notifId, b.build());

        synchronized (ACTIVE_MSGS) {
            ACTIVE_MSGS.remove(cid);
            ACTIVE_MSGS.put(cid, (title != null ? title : "Chat") + ": " + text);
            if (ACTIVE_MSGS.size() > 8) {
                String oldest = ACTIVE_MSGS.keySet().iterator().next();
                ACTIVE_MSGS.remove(oldest);
            }
        }
        updateSummaryNotification(this, nm, chId, useSys);

        if (!useSys && !"silent".equals(soundKey)) {
            WpSoundHelper.playSelectedSound(this);
        }
    }

    private static int notifIdFor(String cid) {
        int id = cid.hashCode();
        if (id == 9001 || id == 9002 || id == 9003) id += 100;
        return id;
    }

    private static void updateSummaryNotification(android.content.Context ctx, NotificationManager nm, String chId, boolean useSys) {
        if (Build.VERSION.SDK_INT < 24 || nm == null) return;
        java.util.List<String> lines;
        synchronized (ACTIVE_MSGS) {
            if (ACTIVE_MSGS.isEmpty()) {
                nm.cancel(SUMMARY_NOTIF_ID);
                return;
            }
            lines = new java.util.ArrayList<>(ACTIVE_MSGS.values());
        }
        boolean en = Strings.isEn(ctx);
        Intent mainIt = new Intent(ctx, MainActivity.class);
        mainIt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent mainPi = PendingIntent.getActivity(ctx, SUMMARY_NOTIF_ID, mainIt, flags);

        Notification.InboxStyle inbox = new Notification.InboxStyle()
            .setBigContentTitle(en ? ("WPgram (" + lines.size() + " chats)") : ("WPgram (чатов: " + lines.size() + ")"));
        for (int i = lines.size() - 1; i >= 0; i--) {
            inbox.addLine(lines.get(i));
        }
        Notification.Builder sb = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(ctx, chId)
            : new Notification.Builder(ctx);
        sb.setContentTitle("WPgram")
          .setContentText(lines.get(lines.size() - 1))
          .setSmallIcon(android.R.drawable.stat_notify_chat)
          .setStyle(inbox)
          .setGroup(MSG_GROUP)
          .setGroupSummary(true)
          .setAutoCancel(true)
          .setOnlyAlertOnce(true)
          .setContentIntent(mainPi);
        if (Build.VERSION.SDK_INT >= 26) sb.setGroupAlertBehavior(Notification.GROUP_ALERT_CHILDREN);
        if (!useSys) sb.setSound(null);
        nm.notify(SUMMARY_NOTIF_ID, sb.build());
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
            nm.cancel(notifIdFor(cid));
            synchronized (ACTIVE_MSGS) {
                ACTIVE_MSGS.remove(cid);
            }
            String soundKey = WpSoundHelper.getSelectedSound(ctx);
            boolean useSys = "system".equals(soundKey);
            updateSummaryNotification(ctx, nm, useSys ? CH_SYS : CH_WP, useSys);
        } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
