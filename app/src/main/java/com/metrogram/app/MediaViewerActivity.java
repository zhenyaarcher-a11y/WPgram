package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

public class MediaViewerActivity extends SwipeBackActivity implements TextureView.SurfaceTextureListener {
    private MediaPlayer mediaPlayer;
    private FileInputStream activeFis;
    private TextureView textureView;
    private SurfaceTexture readySurface;
    private String videoLocalPath, photoUrl, kind, replyText;
    private long msgId = 0;
    private boolean prepared = false;
    private boolean uiVisible = true;
    private boolean userSeeking = false;
    private boolean retriedHttp = false;

    private Win10DotsLoaderView loader;
    private TextView statusTv, timeTv, playPauseTv;
    private LinearLayout uiOverlay, bottomBar, seekRow;
    private SeekBar seekBar;
    private Bitmap loadedBitmap;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tickTask = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && prepared && !userSeeking) {
                try {
                    int pos = mediaPlayer.getCurrentPosition();
                    int dur = Math.max(1, mediaPlayer.getDuration());
                    seekBar.setMax(dur);
                    seekBar.setProgress(pos);
                    timeTv.setText(fmt(pos / 1000) + " / " + fmt(dur / 1000));
                } catch (Exception ignored) {}
            }
            handler.postDelayed(this, 300);
        }
    };

    @Override
    protected android.view.ViewGroup getPersistentBottomBar() { return bottomBar; }

    @Override
    protected boolean isTurnstileContentEnabled() { return false; }

    @Override
    protected boolean isSwipeBlockedForTouch(float rawX, float rawY) { return rawX > ThemeManager.dp(this, 48); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        kind = getIntent().getStringExtra("kind");
        photoUrl = getIntent().getStringExtra("url");
        String localPath = getIntent().getStringExtra("path");
        msgId = getIntent().getLongExtra("msg_id", 0);
        replyText = getIntent().getStringExtra("reply_text");
        final boolean isSecret = getIntent().getBooleanExtra("is_secret", false);
        final int ttlSec = getIntent().getIntExtra("ttl", 0);
        final String secretCid = getIntent().getStringExtra("cid");
        if (isSecret) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        loader = new Win10DotsLoaderView(this);
        loader.setDotColor(0xFFFFFFFF);
        int lSz = ThemeManager.dp(this, 36);
        root.addView(loader, new FrameLayout.LayoutParams(lSz, lSz, Gravity.CENTER));

        statusTv = new TextView(this);
        statusTv.setTextColor(0xFFFFFFFF);
        statusTv.setTextSize(14);
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setVisibility(View.GONE);
        root.addView(statusTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        if ("video".equals(kind)) {
            textureView = new TextureView(this);
            textureView.setSurfaceTextureListener(this);
            textureView.setOnClickListener(v -> toggleUi());
            root.addView(textureView, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        } else {
            ZoomImageView ziv = new ZoomImageView(this, this::toggleUi);
            root.addView(ziv, new FrameLayout.LayoutParams(-1, -1));
            if (photoUrl != null) {
                ApiClient.loadFullImage(this, photoUrl, !isSecret, bmp -> {
                    loader.setVisibility(View.GONE);
                    if (bmp != null) {
                        loadedBitmap = bmp;
                        ziv.setImageBitmap(bmp);
                        if (isSecret && secretCid != null && msgId > 0) {
                            ApiClient.getJson(this, "/open_secret?cid=" + ApiClient.enc(secretCid) + "&msg_id=" + msgId, null);
                        }
                    }
                });
            }
        }

        // Нижний оверлей: ползунок (для видео) + серая плашка WP8
        uiOverlay = new LinearLayout(this);
        uiOverlay.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);

        if ("video".equals(kind)) {
            seekRow = new LinearLayout(this);
            seekRow.setOrientation(LinearLayout.HORIZONTAL);
            seekRow.setGravity(Gravity.CENTER_VERTICAL);
            seekRow.setBackgroundColor(ThemeManager.isLight(this) ? 0xDDF0F0F0 : 0xBB181818);
            seekRow.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));

            seekBar = new SeekBar(this);
            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                    if (fromUser && mediaPlayer != null && prepared) {
                        timeTv.setText(fmt(p / 1000) + " / " + fmt(Math.max(1, mediaPlayer.getDuration()) / 1000));
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar sb) { userSeeking = true; }
                @Override public void onStopTrackingTouch(SeekBar sb) {
                    userSeeking = false;
                    if (mediaPlayer != null && prepared) {
                        try { mediaPlayer.seekTo(sb.getProgress()); } catch (Exception ignored) {}
                    }
                }
            });
            seekRow.addView(seekBar, new LinearLayout.LayoutParams(0, -2, 1f));

            timeTv = new TextView(this);
            timeTv.setText("0:00 / 0:00");
            timeTv.setTextSize(11.5f);
            timeTv.setTextColor(ThemeManager.textColor(this));
            timeTv.setPadding(ThemeManager.dp(this, 8), 0, 0, 0);
            seekRow.addView(timeTv);
            uiOverlay.addView(seekRow);
        }

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        bottomBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));

        int bSz = ThemeManager.dp(this, 32);
        MetroCircleButton btnBack = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        btnBack.setOnClickListener(v -> finish());
        bottomBar.addView(btnBack, new LinearLayout.LayoutParams(bSz, bSz));

        bottomBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        if ("video".equals(kind)) {
            playPauseTv = new TextView(this);
            playPauseTv.setText("❚❚");
            playPauseTv.setTextSize(15);
            playPauseTv.setGravity(Gravity.CENTER);
            playPauseTv.setTextColor(0xFFFFFFFF);
            playPauseTv.setBackgroundColor(ThemeManager.getAccentColor(this));
            LinearLayout.LayoutParams pplp = new LinearLayout.LayoutParams(bSz, bSz);
            pplp.rightMargin = ThemeManager.dp(this, 14);
            playPauseTv.setOnClickListener(v -> togglePlayPause());
            bottomBar.addView(playPauseTv, pplp);
        }

        MetroCircleButton btnSave = new MetroCircleButton(this, MetroCircleButton.IconType.DOWN);
        btnSave.setOnClickListener(v -> saveToDownloads());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(bSz, bSz);
        slp.rightMargin = ThemeManager.dp(this, 14);
        bottomBar.addView(btnSave, slp);

        if (msgId > 0) {
            MetroCircleButton btnReply = new MetroCircleButton(this, MetroCircleButton.IconType.CHAT);
            btnReply.setOnClickListener(v -> {
                Intent res = new Intent();
                res.putExtra("reply_msg_id", msgId);
                res.putExtra("reply_text", replyText != null ? replyText : "");
                setResult(RESULT_OK, res);
                finish();
            });
            bottomBar.addView(btnReply, new LinearLayout.LayoutParams(bSz, bSz));
        }

        uiOverlay.addView(bottomBar, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 44)));
        root.addView(uiOverlay, olp);
        if (isSecret) {
            final TextView secBadge = new TextView(this);
            secBadge.setTextColor(0xFFFFFFFF);
            secBadge.setBackgroundColor(0xBBFF3B30);
            secBadge.setTextSize(13);
            secBadge.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));
            secBadge.setText(ttlSec > 0 ? ((Strings.isEn(this) ? "Timer: " + ttlSec + "s" : "Таймер: " + ttlSec + "с")) : (Strings.isEn(this) ? "1 view" : "1 просмотр"));
            FrameLayout.LayoutParams sblp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            sblp.setMargins(0, ThemeManager.dp(this, 14), ThemeManager.dp(this, 14), 0);
            root.addView(secBadge, sblp);
            if (ttlSec > 0) {
                final int[] rem = new int[]{ttlSec};
                Runnable cd = new Runnable() {
                    @Override public void run() {
                        rem[0]--;
                        if (rem[0] <= 0) {
                            finish();
                            return;
                        }
                        secBadge.setText((Strings.isEn(MediaViewerActivity.this) ? "Timer: " + rem[0] + "s" : "Таймер: " + rem[0] + "с"));
                        handler.postDelayed(this, 1000);
                    }
                };
                handler.postDelayed(cd, 1000);
            }
        }
        setContentView(root);

        if ("video".equals(kind)) {
            if (localPath != null && !localPath.isEmpty()) {
                videoLocalPath = localPath;
                loader.setVisibility(View.GONE);
                tryStartVideo();
            } else if (photoUrl != null) {
                ApiClient.downloadToCache(this, photoUrl, ".mp4", file -> {
                    loader.setVisibility(View.GONE);
                    if (file != null) {
                        videoLocalPath = file.getAbsolutePath();
                        tryStartVideo();
                    } else {
                        statusTv.setText((Strings.isEn(this) ? "Failed to load video" : "Не удалось загрузить видео"));
                        statusTv.setVisibility(View.VISIBLE);
                    }
                });
            }
        }
    }

    private void toggleUi() {
        uiVisible = !uiVisible;
        uiOverlay.animate().alpha(uiVisible ? 1f : 0f).setDuration(180)
            .withStartAction(() -> { if (uiVisible) uiOverlay.setVisibility(View.VISIBLE); })
            .withEndAction(() -> { if (!uiVisible) uiOverlay.setVisibility(View.GONE); })
            .start();
    }

    private void togglePlayPause() {
        if (mediaPlayer == null || !prepared) return;
        try {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.pause();
                if (playPauseTv != null) playPauseTv.setText("▶");
            } else {
                mediaPlayer.start();
                if (playPauseTv != null) playPauseTv.setText("❚❚");
            }
        } catch (Exception ignored) {}
    }

    private void saveToDownloads() {
        new Thread(() -> {
            boolean ok = false;
            try {
                File dlDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "WPgram");
                if (!dlDir.exists()) dlDir.mkdirs();
                if ("video".equals(kind) && videoLocalPath != null) {
                    File dst = new File(dlDir, "metrogram_" + System.currentTimeMillis() + ".mp4");
                    try (FileInputStream in = new FileInputStream(videoLocalPath); FileOutputStream out = new FileOutputStream(dst)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                    ok = true;
                } else if (loadedBitmap != null) {
                    File dst = new File(dlDir, "metrogram_" + System.currentTimeMillis() + ".jpg");
                    try (FileOutputStream out = new FileOutputStream(dst)) {
                        loadedBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out);
                    }
                    ok = true;
                }
            } catch (Exception ignored) {}
            final boolean res = ok;
            runOnUiThread(() -> Toast.makeText(this, res ? (Strings.isEn(this) ? "Saved to Downloads/WPgram" : "Сохранено в Downloads/WPgram") : (Strings.isEn(this) ? "Save error" : "Ошибка сохранения"), Toast.LENGTH_SHORT).show());
        }).start();
    }

    private void tryStartVideo() {
        if (videoLocalPath == null || readySurface == null) return;
        releasePlayer();
        prepared = false;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            File vf = new File(videoLocalPath);
            activeFis = new FileInputStream(vf);
            mp.setDataSource(activeFis.getFD(), 0, vf.length());
            mp.setSurface(new Surface(readySurface));
            mp.setOnVideoSizeChangedListener((m, vw, vh) -> adjustAspect(vw, vh));
            mp.setOnPreparedListener(m -> {
                prepared = true;
                adjustAspect(m.getVideoWidth(), m.getVideoHeight());
                m.start();
                if (playPauseTv != null) playPauseTv.setText("❚❚");
                handler.post(tickTask);
            });
            mp.setOnCompletionListener(m -> {
                if (playPauseTv != null) playPauseTv.setText("▶");
            });
            mp.setOnErrorListener((m, what, extra) -> {
                if (photoUrl != null && !photoUrl.isEmpty() && !retriedHttp) {
                    retriedHttp = true;
                    tryHttpStream();
                } else {
                    statusTv.setText((Strings.isEn(this) ? "Playback error (" : "Ошибка воспроизведения (") + what + ", " + extra + ")");
                    statusTv.setVisibility(View.VISIBLE);
                }
                return true;
            });
            mp.prepareAsync();
            mediaPlayer = mp;
        } catch (Exception ex) {
            statusTv.setText((Strings.isEn(this) ? "Failed to open video" : "Не удалось открыть видео"));
            statusTv.setVisibility(View.VISIBLE);
        }
    }

    private void adjustAspect(int vw, int vh) {
        if (textureView == null || vw <= 0 || vh <= 0) return;
        int tw = textureView.getWidth();
        int th = textureView.getHeight();
        if (tw <= 0 || th <= 0) return;
        float videoRatio = (float) vw / vh;
        float viewRatio = (float) tw / th;
        float sx = 1f, sy = 1f;
        if (videoRatio > viewRatio) sy = viewRatio / videoRatio;
        else sx = videoRatio / viewRatio;
        Matrix m = new Matrix();
        m.setScale(sx, sy, tw / 2f, th / 2f);
        textureView.setTransform(m);
    }

    private void tryHttpStream() {
        if (photoUrl == null || readySurface == null) return;
        releasePlayer();
        prepared = false;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            mp.setDataSource(ApiClient.getServerUrl(this) + photoUrl);
            mp.setSurface(new Surface(readySurface));
            mp.setOnVideoSizeChangedListener((m, vw, vh) -> adjustAspect(vw, vh));
            mp.setOnPreparedListener(m -> {
                prepared = true;
                adjustAspect(m.getVideoWidth(), m.getVideoHeight());
                m.start();
                if (playPauseTv != null) playPauseTv.setText("❚❚");
                handler.post(tickTask);
            });
            mp.setOnErrorListener((m, what, extra) -> {
                statusTv.setText((Strings.isEn(this) ? "Video error (" : "Ошибка видео (") + what + "/" + extra + ")");
                statusTv.setVisibility(View.VISIBLE);
                return true;
            });
            mp.prepareAsync();
            mediaPlayer = mp;
        } catch (Exception ex) {
            statusTv.setText((Strings.isEn(this) ? "Failed to open video" : "Не удалось открыть видео"));
            statusTv.setVisibility(View.VISIBLE);
        }
    }

    private void releasePlayer() {
        handler.removeCallbacks(tickTask);
        prepared = false;
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (Exception ignored) {}
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (activeFis != null) {
            try { activeFis.close(); } catch (Exception ignored) {}
            activeFis = null;
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        readySurface = surface;
        if (videoLocalPath != null && mediaPlayer == null) tryStartVideo();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        readySurface = null;
        releasePlayer();
        return true;
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }

    private static String fmt(int sec) {
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }

    // Pinch-to-zoom + Pan + Double-tap + Single-tap ImageView
    private static class ZoomImageView extends ImageView {
        private final Matrix matrix = new Matrix();
        private float scale = 1f;
        private float minScale = 1f;
        private final PointF last = new PointF();
        private boolean dragging = false;
        private final ScaleGestureDetector scaleDet;
        private final GestureDetector gestDet;
        private Bitmap bmpRef;

        ZoomImageView(Context ctx, final Runnable onSingleTap) {
            super(ctx);
            setScaleType(ScaleType.MATRIX);
            scaleDet = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(ScaleGestureDetector d) {
                    float f = d.getScaleFactor();
                    float next = Math.max(minScale, Math.min(minScale * 5f, scale * f));
                    float realF = next / scale;
                    scale = next;
                    matrix.postScale(realF, realF, d.getFocusX(), d.getFocusY());
                    setImageMatrix(matrix);
                    return true;
                }
            });
            gestDet = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                    onSingleTap.run();
                    return true;
                }
                @Override public boolean onDoubleTap(MotionEvent e) {
                    if (scale > minScale * 1.3f) {
                        fitToScreen();
                    } else {
                        float target = minScale * 2.5f;
                        float f = target / scale;
                        scale = target;
                        matrix.postScale(f, f, e.getX(), e.getY());
                        setImageMatrix(matrix);
                    }
                    return true;
                }
            });
        }

        @Override
        public void setImageBitmap(Bitmap bm) {
            super.setImageBitmap(bm);
            bmpRef = bm;
            post(this::fitToScreen);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            fitToScreen();
        }

        private void fitToScreen() {
            if (bmpRef == null || getWidth() <= 0 || getHeight() <= 0) return;
            float vw = getWidth(), vh = getHeight();
            float bw = bmpRef.getWidth(), bh = bmpRef.getHeight();
            minScale = Math.min(vw / bw, vh / bh);
            scale = minScale;
            matrix.reset();
            matrix.postScale(scale, scale);
            matrix.postTranslate((vw - bw * scale) / 2f, (vh - bh * scale) / 2f);
            setImageMatrix(matrix);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            scaleDet.onTouchEvent(ev);
            gestDet.onTouchEvent(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    last.set(ev.getX(), ev.getY());
                    dragging = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (dragging && !scaleDet.isInProgress() && scale > minScale * 1.05f) {
                        matrix.postTranslate(ev.getX() - last.x, ev.getY() - last.y);
                        setImageMatrix(matrix);
                    }
                    last.set(ev.getX(), ev.getY());
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    break;
            }
            return true;
        }
    }
}
