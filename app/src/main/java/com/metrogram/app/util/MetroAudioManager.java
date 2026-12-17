package com.metrogram.app.util;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import com.metrogram.app.MetroAudioService;
import com.metrogram.app.net.ApiClient;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class MetroAudioManager {
    public static class Track {
        public final String url;
        public final String title;
        public final String artist;

        public Track(String url, String title, String artist) {
            this.url = url != null ? url : "";
            this.title = (title != null && !title.isEmpty()) ? title : "Аудио";
            this.artist = artist != null ? artist : "";
        }
    }

    public interface Listener {
        void onAudioStateChanged();
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Track> QUEUE = new ArrayList<>();
    private static int currentIndex = -1;
    private static MediaPlayer player = null;
    private static FileInputStream activeFis = null;
    private static boolean playing = false;
    private static boolean paused = false;
    private static boolean loading = false;
    private static String errorText = "";
    private static int playSeq = 0;

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            if (!playing || player == null) return;
            notifyListeners();
            MAIN.postDelayed(this, 300);
        }
    };

    public static void addListener(Listener l) {
        if (l != null && !LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    private static void notifyListeners() {
        for (Listener l : LISTENERS) {
            try { l.onAudioStateChanged(); } catch (Exception ignored) {}
        }
    }

    private static void updateService(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        try {
            if (!hasActiveTrack()) {
                app.stopService(new Intent(app, MetroAudioService.class));
                return;
            }
            Intent it = new Intent(app, MetroAudioService.class);
            it.setAction(MetroAudioService.ACTION_UPDATE);
            if (Build.VERSION.SDK_INT >= 26) {
                app.startForegroundService(it);
            } else {
                app.startService(it);
            }
        } catch (Exception ignored) {}
    }

    public static boolean hasActiveTrack() {
        return currentIndex >= 0 && currentIndex < QUEUE.size() && (loading || playing || paused);
    }

    public static Track getCurrentTrack() {
        if (currentIndex >= 0 && currentIndex < QUEUE.size()) return QUEUE.get(currentIndex);
        return null;
    }

    public static String getActiveUrl() {
        Track t = getCurrentTrack();
        return t != null ? t.url : "";
    }

    public static boolean isPlaying() { return playing; }
    public static boolean isPaused() { return paused; }
    public static boolean isLoading() { return loading; }
    public static String getErrorText() { return errorText; }
    public static int getQueueSize() { return QUEUE.size(); }
    public static List<Track> getQueue() { return new ArrayList<>(QUEUE); }
    public static void playIndex(Context ctx, int idx) {
        if (idx >= 0 && idx < QUEUE.size()) playAt(ctx, idx);
    }
    public static int getCurrentIndex() { return currentIndex; }

    public static int getCurrentPositionMs() {
        try {
            if (player != null && (playing || paused)) return Math.max(0, player.getCurrentPosition());
        } catch (Exception ignored) {}
        return 0;
    }

    public static int getDurationMs() {
        try {
            if (player != null && (playing || paused)) return Math.max(0, player.getDuration());
        } catch (Exception ignored) {}
        return 0;
    }

    public static String fmtSec(int sec) {
        if (sec < 0) sec = 0;
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }

    public static void playQueue(Context ctx, List<Track> tracks, int startIndex) {
        if (tracks == null || tracks.isEmpty()) return;
        int idx = Math.max(0, Math.min(tracks.size() - 1, startIndex));
        Track target = tracks.get(idx);
        Track cur = getCurrentTrack();
        if (cur != null && cur.url.equals(target.url) && (playing || paused || loading)) {
            togglePlayPause(ctx);
            return;
        }
        QUEUE.clear();
        QUEUE.addAll(tracks);
        playAt(ctx, idx);
    }

    public static void playSingle(Context ctx, String url, String title, String artist) {
        List<Track> single = new ArrayList<>();
        single.add(new Track(url, title, artist));
        playQueue(ctx, single, 0);
    }

    public static void togglePlayPause(Context ctx) {
        if (loading) return;
        if (playing && player != null) {
            try {
                player.pause();
                playing = false;
                paused = true;
                MAIN.removeCallbacks(TICK);
                notifyListeners();
                updateService(ctx);
            } catch (Exception ex) {
                stop(ctx);
            }
            return;
        }
        if (paused && player != null) {
            try {
                player.start();
                playing = true;
                paused = false;
                MAIN.post(TICK);
                notifyListeners();
                updateService(ctx);
            } catch (Exception ex) {
                stop(ctx);
            }
            return;
        }
        if (currentIndex >= 0 && currentIndex < QUEUE.size()) {
            playAt(ctx, currentIndex);
        }
    }

    public static void next(Context ctx) {
        if (QUEUE.isEmpty()) return;
        if (currentIndex + 1 < QUEUE.size()) {
            playAt(ctx, currentIndex + 1);
        } else {
            playAt(ctx, 0);
        }
    }

    public static void prev(Context ctx) {
        if (QUEUE.isEmpty()) return;
        if (getCurrentPositionMs() > 3000 && player != null) {
            try {
                player.seekTo(0);
                notifyListeners();
                updateService(ctx);
                return;
            } catch (Exception ignored) {}
        }
        int prevIdx = currentIndex - 1;
        if (prevIdx < 0) prevIdx = QUEUE.size() - 1;
        playAt(ctx, prevIdx);
    }

    public static void seekTo(Context ctx, long posMs) {
        if (player != null && (playing || paused)) {
            try {
                player.seekTo((int) posMs);
                notifyListeners();
                updateService(ctx);
            } catch (Exception ignored) {}
        }
    }

    public static void stop(Context ctx) {
        playSeq++;
        releasePlayer();
        playing = false;
        paused = false;
        loading = false;
        errorText = "";
        currentIndex = -1;
        QUEUE.clear();
        MAIN.removeCallbacks(TICK);
        notifyListeners();
        updateService(ctx);
    }

    private static void releasePlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        if (activeFis != null) {
            try { activeFis.close(); } catch (Exception ignored) {}
            activeFis = null;
        }
    }

    private static void playAt(final Context ctx, final int idx) {
        if (ctx == null || idx < 0 || idx >= QUEUE.size()) return;
        final Context app = ctx.getApplicationContext();
        final int seq = ++playSeq;
        releasePlayer();
        MAIN.removeCallbacks(TICK);
        currentIndex = idx;
        playing = false;
        paused = false;
        loading = true;
        errorText = "";
        notifyListeners();
        updateService(app);

        final Track track = QUEUE.get(idx);
        if (ThemeManager.isStreamingEnabled(app) && track.url != null && track.url.startsWith("/") && !track.url.contains("voice")) {
            new Thread(() -> {
                try {
                    MediaPlayer mp = new MediaPlayer();
                    if (Build.VERSION.SDK_INT >= 21) {
                        mp.setAudioAttributes(new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build());
                    } else {
                        mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
                    }
                    mp.setDataSource(ApiClient.getServerUrl(app) + track.url);
                    mp.prepare();
                    MAIN.post(() -> {
                        if (seq != playSeq) { try { mp.release(); } catch (Exception ignored) {} return; }
                        loading = false;
                        mp.start();
                        player = mp;
                        playing = true;
                        paused = false;
                        mp.setOnCompletionListener(p -> {
                            if (seq != playSeq) return;
                            if (currentIndex + 1 < QUEUE.size()) playAt(app, currentIndex + 1);
                            else { playing = false; paused = false; notifyListeners(); updateService(app); }
                        });
                        notifyListeners();
                        updateService(app);
                    });
                } catch (Exception streamErr) {
                    MAIN.post(() -> {
                        if (seq == playSeq) downloadAndPlay(app, track, seq);
                    });
                }
            }).start();
            return;
        }
        downloadAndPlay(app, track, seq);
    }

    private static void downloadAndPlay(final Context app, final Track track, final int seq) {
        ApiClient.downloadToCache(app, track.url, ".ogg", downloaded -> {
            if (seq != playSeq) return;
            if (downloaded == null) {
                loading = false;
                errorText = "Ошибка загрузки";
                currentIndex = -1;
                notifyListeners();
                updateService(app);
                return;
            }
            new Thread(() -> {
                java.io.File playFile = downloaded;
                if (OggOpusToWav.isOggFile(downloaded)) {
                    java.io.File wav = OggOpusToWav.decodeToWav(downloaded);
                    if (wav != null && wav.exists()) playFile = wav;
                }
                final java.io.File file = playFile;
                MAIN.post(() -> {
                    if (seq != playSeq) return;
                    loading = false;
                    try {
                MediaPlayer mp = new MediaPlayer();
                if (Build.VERSION.SDK_INT >= 21) {
                    mp.setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
                } else {
                    mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
                }
                try {
                    mp.setDataSource(file.getAbsolutePath());
                    mp.prepare();
                } catch (Exception e1) {
                    mp.reset();
                    mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
                    try {
                        activeFis = new FileInputStream(file);
                        mp.setDataSource(activeFis.getFD(), 0, file.length());
                        mp.prepare();
                    } catch (Exception e2) {
                        try { if (activeFis != null) activeFis.close(); } catch (Exception ignored) {}
                        activeFis = null;
                        mp.reset();
                        mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
                        mp.setDataSource(ApiClient.getServerUrl(app) + track.url);
                        mp.prepare();
                    }
                }
                mp.start();
                player = mp;
                playing = true;
                paused = false;
                mp.setOnCompletionListener(p -> {
                    if (seq != playSeq) return;
                    if (currentIndex + 1 < QUEUE.size()) {
                        playAt(app, currentIndex + 1);
                    } else {
                        stop(app);
                    }
                });
                MAIN.post(TICK);
                notifyListeners();
                updateService(app);
                    } catch (Exception ex) {
                        releasePlayer();
                        errorText = "Ошибка аудио";
                        currentIndex = -1;
                        notifyListeners();
                        updateService(app);
                    }
                });
            }).start();
        });
    }
}
