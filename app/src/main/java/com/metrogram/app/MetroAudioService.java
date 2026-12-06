package com.metrogram.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.Strings;

public class MetroAudioService extends Service {
    public static final String ACTION_UPDATE = "com.metrogram.app.AUDIO_UPDATE";
    public static final String ACTION_TOGGLE = "com.metrogram.app.AUDIO_TOGGLE";
    public static final String ACTION_PREV = "com.metrogram.app.AUDIO_PREV";
    public static final String ACTION_NEXT = "com.metrogram.app.AUDIO_NEXT";
    public static final String ACTION_STOP = "com.metrogram.app.AUDIO_STOP";

    private static final String CH_AUDIO = "wpgram_audio_player";
    private static final int NOTIF_ID = 9002;
    private MediaSession mediaSession;

    @Override
    public void onCreate() {
        super.onCreate();
        mediaSession = new MediaSession(this, "WPgramAudio");
        if (Build.VERSION.SDK_INT < 26) {
            mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        }
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { MetroAudioManager.togglePlayPause(MetroAudioService.this); }
            @Override public void onPause() { MetroAudioManager.togglePlayPause(MetroAudioService.this); }
            @Override public void onSkipToNext() { MetroAudioManager.next(MetroAudioService.this); }
            @Override public void onSkipToPrevious() { MetroAudioManager.prev(MetroAudioService.this); }
            @Override public void onStop() { MetroAudioManager.stop(MetroAudioService.this); }
            @Override public void onSeekTo(long pos) { MetroAudioManager.seekTo(MetroAudioService.this, pos); }
        });
        mediaSession.setActive(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_TOGGLE.equals(action)) {
            MetroAudioManager.togglePlayPause(this);
        } else if (ACTION_PREV.equals(action)) {
            MetroAudioManager.prev(this);
        } else if (ACTION_NEXT.equals(action)) {
            MetroAudioManager.next(this);
        } else if (ACTION_STOP.equals(action)) {
            MetroAudioManager.stop(this);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!MetroAudioManager.hasActiveTrack()) {
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        updateNotification();
        return START_NOT_STICKY;
    }

    private void updateNotification() {
        MetroAudioManager.Track t = MetroAudioManager.getCurrentTrack();
        if (t == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                    CH_AUDIO,
                    Strings.isEn(this) ? "WPgram Audio Player" : "Аудиоплеер WPgram",
                    NotificationManager.IMPORTANCE_LOW
                );
                ch.setSound(null, null);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }

        boolean isPlaying = MetroAudioManager.isPlaying();
        boolean isLoading = MetroAudioManager.isLoading();
        long pos = MetroAudioManager.getCurrentPositionMs();
        long dur = MetroAudioManager.getDurationMs();

        int piFlags = Build.VERSION.SDK_INT >= 23
            ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
            : PendingIntent.FLAG_UPDATE_CURRENT;

        Intent openIt = new Intent(this, AudioPlayerActivity.class);
        openIt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(this, 10, openIt, piFlags);

        if (mediaSession != null) {
            mediaSession.setSessionActivity(contentPi);
            String artist = (t.artist == null || t.artist.isEmpty()) ? "WPgram" : t.artist;
            MediaMetadata.Builder mmb = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, t.title)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, artist);
            if (dur > 0) mmb.putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
            mediaSession.setMetadata(mmb.build());

            int state = isLoading ? PlaybackState.STATE_BUFFERING
                : (isPlaying ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED);
            long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SEEK_TO;
            mediaSession.setPlaybackState(new PlaybackState.Builder()
                .setActions(actions)
                .setState(state, pos, isPlaying ? 1.0f : 0f, SystemClock.elapsedRealtime())
                .build());
        }

        PendingIntent prevPi = PendingIntent.getService(this, 11, new Intent(this, MetroAudioService.class).setAction(ACTION_PREV), piFlags);
        PendingIntent togglePi = PendingIntent.getService(this, 12, new Intent(this, MetroAudioService.class).setAction(ACTION_TOGGLE), piFlags);
        PendingIntent nextPi = PendingIntent.getService(this, 13, new Intent(this, MetroAudioService.class).setAction(ACTION_NEXT), piFlags);
        PendingIntent stopPi = PendingIntent.getService(this, 14, new Intent(this, MetroAudioService.class).setAction(ACTION_STOP), piFlags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CH_AUDIO)
            : new Notification.Builder(this);

        String sub = (t.artist == null || t.artist.isEmpty()) ? "WPgram" : t.artist;
        if (isLoading) sub = Strings.get(this, "loading");
        else if (dur > 0) sub = ((t.artist == null || t.artist.isEmpty()) ? "" : (t.artist + " • ")) + MetroAudioManager.fmtSec((int) (pos / 1000)) + " / " + MetroAudioManager.fmtSec((int) (dur / 1000));

        b.setContentTitle(t.title)
         .setContentText(sub)
         .setSmallIcon(isPlaying ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
         .setCategory(Notification.CATEGORY_TRANSPORT)
         .setVisibility(Notification.VISIBILITY_PUBLIC)
         .setShowWhen(false)
         .setContentIntent(contentPi)
         .setOngoing(isPlaying)
         .setOnlyAlertOnce(true)
         .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous, Strings.isEn(this) ? "Prev" : "Назад", prevPi).build())
         .addAction(new Notification.Action.Builder(
             isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
             Strings.isEn(this) ? (isPlaying ? "Pause" : "Play") : (isPlaying ? "Пауза" : "Играть"), togglePi).build())
         .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next, Strings.isEn(this) ? "Next" : "Вперёд", nextPi).build())
         .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, Strings.isEn(this) ? "Close" : "Закрыть", stopPi).build());

        if (mediaSession != null) {
            b.setStyle(new Notification.MediaStyle()
                .setMediaSession(mediaSession.getSessionToken())
                .setShowActionsInCompactView(0, 1, 2));
        }

        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    @Override
    public void onDestroy() {
        if (mediaSession != null) {
            try {
                mediaSession.setActive(false);
                mediaSession.release();
            } catch (Exception ignored) {}
            mediaSession = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
