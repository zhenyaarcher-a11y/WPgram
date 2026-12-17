package com.metrogram.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.SoundPool;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.HashSet;

public class WpSoundHelper {
    private static final String PREFS = "metrogram_prefs";

    public static final String[][] SOUNDS = {
        {"wp8_alert", "Windows Phone 8 — Alert 01 (Классический)"},
        {"wp8_tritone", "Windows Phone 8 — Tri-Tone (Сообщение)"},
        {"lumia_ping", "Nokia Lumia — Crystal Ping"},
        {"wp8_soft", "Windows Phone 8.1 — Soft Bell"},
        {"system", "Системный звук Android"},
        {"silent", "Без звука"}
    };

    public static boolean isChatMutedLocal(Context c, String cid) {
        if (cid == null) return false;
        java.util.Set<String> s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("muted_cids", null);
        return s != null && s.contains(cid);
    }

    public static void setChatMutedLocal(Context c, String cid, boolean muted) {
        if (cid == null) return;
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        java.util.Set<String> old = p.getStringSet("muted_cids", null);
        java.util.Set<String> copy = old != null ? new java.util.HashSet<>(old) : new java.util.HashSet<>();
        if (muted) copy.add(cid);
        else copy.remove(cid);
        p.edit().putStringSet("muted_cids", copy).apply();
    }

    public static boolean isNotificationsEnabled(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("notif_enabled", true);
    }

    public static boolean isNotifyOnMentionInMuted(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("notif_mention_muted", true);
    }

    public static void setNotifyOnMentionInMuted(Context c, boolean en) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("notif_mention_muted", en).apply();
    }

    public static void setNotificationsEnabled(Context c, boolean en) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("notif_enabled", en).apply();
    }

    public static boolean isUiSoundsEnabled(Context c) {
        return c == null || c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("ui_sounds_enabled", true);
    }

    public static void setUiSoundsEnabled(Context c, boolean en) {
        if (c != null) c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("ui_sounds_enabled", en).apply();
    }

    private static SoundPool uiPool;
    private static final HashMap<String, Integer> uiSoundIds = new HashMap<>();
    private static final HashSet<Integer> uiLoadedIds = new HashSet<>();
    private static final HashSet<Integer> uiPendingPlay = new HashSet<>();

    private static synchronized void ensureUiPool() {
        if (uiPool != null) return;
        AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
        uiPool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build();
        uiPool.setOnLoadCompleteListener((sp, sampleId, status) -> {
            synchronized (WpSoundHelper.class) {
                if (status == 0) {
                    uiLoadedIds.add(sampleId);
                    if (uiPendingPlay.remove(sampleId)) {
                        sp.play(sampleId, 0.55f, 0.55f, 1, 0, 1.0f);
                    }
                } else {
                    uiPendingPlay.remove(sampleId);
                }
            }
        });
    }

    private static void playUiWav(Context c, String name) {
        if (c == null || !isUiSoundsEnabled(c) || !isRingerNormal(c) || "silent".equals(getSelectedSound(c))) return;
        try {
            ensureUiPool();
            synchronized (WpSoundHelper.class) {
                Integer sid = uiSoundIds.get(name);
                if (sid != null) {
                    if (uiLoadedIds.contains(sid)) {
                        uiPool.play(sid, 0.55f, 0.55f, 1, 0, 1.0f);
                    } else {
                        uiPendingPlay.add(sid);
                    }
                    return;
                }
                AssetFileDescriptor afd = c.getAssets().openFd("sounds/" + name + ".wav");
                int newId = uiPool.load(afd, 1);
                afd.close();
                if (newId > 0) {
                    uiSoundIds.put(name, newId);
                    uiPendingPlay.add(newId);
                }
            }
        } catch (Exception ignored) {}
    }

    public static void playUiSelect(Context c) { playUiWav(c, "select"); }
    public static void playUiActivate(Context c) { playUiWav(c, "activate"); }
    public static void playUiConfirm(Context c) { playUiWav(c, "confirm"); }
    public static void playUiReject(Context c) { playUiWav(c, "reject"); }
    public static void playUiOpen(Context c) { playUiWav(c, "open"); }
    public static void playUiClose(Context c) { playUiWav(c, "close"); }
    public static void playUiToggle(Context c, boolean on) { playUiWav(c, on ? "toggle-on" : "toggle-off"); }

    public static String getSelectedSound(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("notif_sound", "wp8_alert");
    }

    public static void setSelectedSound(Context c, String key) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("notif_sound", key).apply();
    }

    public static String getSoundLabel(Context c, String key) {
        boolean en = Strings.isEn(c);
        if ("wp8_alert".equals(key)) return en ? "Windows Phone 8 — Alert 01 (Classic)" : "Windows Phone 8 — Alert 01 (Классический)";
        if ("wp8_tritone".equals(key)) return en ? "Windows Phone 8 — Tri-Tone (Message)" : "Windows Phone 8 — Tri-Tone (Сообщение)";
        if ("lumia_ping".equals(key)) return "Nokia Lumia — Crystal Ping";
        if ("wp8_soft".equals(key)) return "Windows Phone 8.1 — Soft Bell";
        if ("system".equals(key)) return en ? "Android system sound" : "Системный звук Android";
        if ("silent".equals(key)) return en ? "Silent" : "Без звука";
        for (String[] row : SOUNDS) if (row[0].equals(key)) return row[1];
        return SOUNDS[0][1];
    }

    public static String getSelectedSoundLabel(Context c) {
        return getSoundLabel(c, getSelectedSound(c));
    }

    public static void playSelectedSound(Context c) {
        String key = getSelectedSound(c);
        if ("silent".equals(key)) return;
        if ("system".equals(key)) {
            try {
                Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                Ringtone r = RingtoneManager.getRingtone(c, u);
                if (r != null) r.play();
            } catch (Exception ignored) {}
            return;
        }
        try {
            File f = ensureWav(c, key);
            if (f != null && f.exists()) {
                MediaPlayer mp = new MediaPlayer();
                mp.setAudioStreamType(AudioManager.STREAM_NOTIFICATION);
                mp.setDataSource(f.getAbsolutePath());
                mp.prepare();
                mp.start();
                mp.setOnCompletionListener(MediaPlayer::release);
            }
        } catch (Exception ignored) {}
    }

    public static boolean isRingerNormal(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            return am == null || am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
        } catch (Exception e) {
            return true;
        }
    }

    public static void playInChatOutgoing(Context c) {
        if (!isRingerNormal(c) || "silent".equals(getSelectedSound(c))) return;
        playWavKey(c, "inchat_out");
    }

    public static void playInChatIncoming(Context c) {
        if (!isRingerNormal(c) || "silent".equals(getSelectedSound(c))) return;
        playWavKey(c, "inchat_in");
    }

    private static void playWavKey(final Context c, final String key) {
        new Thread(() -> {
            try {
                File f = ensureWav(c, key);
                if (f != null && f.exists()) {
                    MediaPlayer mp = new MediaPlayer();
                    mp.setAudioStreamType(AudioManager.STREAM_NOTIFICATION);
                    mp.setDataSource(f.getAbsolutePath());
                    mp.prepare();
                    mp.start();
                    mp.setOnCompletionListener(MediaPlayer::release);
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private static File ensureWav(Context c, String key) {
        File dir = new File(c.getFilesDir(), "wp_sounds");
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, key + ".wav");
        if (f.exists() && f.length() > 100) return f;

        double[][] notes;
        if ("inchat_out".equals(key)) {
            notes = new double[][]{{659.25, 0.045}, {987.77, 0.075}};
        } else if ("inchat_in".equals(key)) {
            notes = new double[][]{{1046.50, 0.055}, {1396.91, 0.11}};
        } else if ("wp8_tritone".equals(key)) {
            notes = new double[][]{{880.0, 0.11}, {1174.66, 0.11}, {1567.98, 0.24}};
        } else if ("lumia_ping".equals(key)) {
            notes = new double[][]{{1318.51, 0.08}, {1975.53, 0.28}};
        } else if ("wp8_soft".equals(key)) {
            notes = new double[][]{{783.99, 0.14}, {1046.50, 0.28}};
        } else {
            // wp8_alert
            notes = new double[][]{{1046.50, 0.10}, {1396.91, 0.26}};
        }
        writeChimeWav(f, notes);
        return f;
    }

    private static void writeChimeWav(File out, double[][] notes) {
        int sr = 22050;
        int totalSamples = 0;
        for (double[] n : notes) totalSamples += (int) (sr * n[1]);
        byte[] pcm = new byte[totalSamples * 2];
        int offset = 0;
        for (double[] n : notes) {
            double freq = n[0];
            int count = (int) (sr * n[1]);
            for (int i = 0; i < count; i++) {
                double t = (double) i / sr;
                double env = Math.min(1.0, i / 160.0) * Math.exp(-5.5 * t / n[1]);
                double s = (Math.sin(2.0 * Math.PI * freq * t) + 0.25 * Math.sin(4.0 * Math.PI * freq * t)) * env * 0.55;
                short val = (short) Math.max(-32767, Math.min(32767, s * 32767));
                pcm[offset++] = (byte) (val & 0xFF);
                pcm[offset++] = (byte) ((val >> 8) & 0xFF);
            }
        }
        try (FileOutputStream fos = new FileOutputStream(out)) {
            int dataLen = pcm.length;
            int totalLen = 36 + dataLen;
            fos.write(new byte[]{'R','I','F','F'});
            writeIntLE(fos, totalLen);
            fos.write(new byte[]{'W','A','V','E','f','m','t',' '});
            writeIntLE(fos, 16);
            writeShortLE(fos, (short) 1);
            writeShortLE(fos, (short) 1);
            writeIntLE(fos, sr);
            writeIntLE(fos, sr * 2);
            writeShortLE(fos, (short) 2);
            writeShortLE(fos, (short) 16);
            fos.write(new byte[]{'d','a','t','a'});
            writeIntLE(fos, dataLen);
            fos.write(pcm);
        } catch (Exception ignored) {}
    }

    private static void writeIntLE(FileOutputStream fos, int v) throws Exception {
        fos.write(v & 0xFF); fos.write((v >> 8) & 0xFF); fos.write((v >> 16) & 0xFF); fos.write((v >> 24) & 0xFF);
    }

    private static void writeShortLE(FileOutputStream fos, short v) throws Exception {
        fos.write(v & 0xFF); fos.write((v >> 8) & 0xFF);
    }
}
