package com.metrogram.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Outline;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Build;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import com.metrogram.app.MediaViewerActivity;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.util.ThemeManager;

public class MetroVideoNoteView extends FrameLayout implements TextureView.SurfaceTextureListener {
    private final TextureView textureView;
    private final ImageView thumbView;
    private final Win10DotsLoaderView loader;
    private final VolumeIconView badgeTv;
    private final TextView centerPlayTv;
    private final boolean isCircle;
    private final boolean isGif;
    private boolean muted = true;
    private boolean expanded = false;
    private MediaPlayer activeMp = null;
    private java.io.FileInputStream activeFis = null;
    private SurfaceTexture readySurface = null;
    private String localPath = null;
    private final String videoUrl;
    private long msgId = 0;
    private String replyText = "";
    private Runnable onOpenListener = null;
    public void setMessageMeta(long id, String txt) { this.msgId = id; this.replyText = txt; }
    public void setOnOpenListener(Runnable r) { this.onOpenListener = r; }
    public void setMiniThumb(String b64) {
        if (b64 == null || b64.isEmpty() || thumbView.getDrawable() != null) return;
        try {
            byte[] mt = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
            android.graphics.Bitmap mb = android.graphics.BitmapFactory.decodeByteArray(mt, 0, mt.length);
            if (mb != null) thumbView.setImageBitmap(mb);
        } catch (Exception ignored) {}
    }
    private final int smallSz, bigSz;

    public MetroVideoNoteView(Context ctx, final String videoUrl, final String thumbUrl, final boolean isCircle) {
        this(ctx, videoUrl, thumbUrl, isCircle, false);
    }

    public MetroVideoNoteView(Context ctx, final String videoUrl, final String thumbUrl, final boolean isCircle, final boolean isGif) {
        super(ctx);
        this.isCircle = isCircle;
        this.isGif = isGif;
        this.videoUrl = videoUrl;
        this.smallSz = ThemeManager.dp(ctx, 176);
        this.bigSz = ThemeManager.dp(ctx, 248);

        int w = isCircle ? smallSz : ThemeManager.dp(ctx, 220);
        int h = isCircle ? smallSz : ThemeManager.dp(ctx, 156);
        setLayoutParams(new LayoutParams(w, h));
        setBackgroundColor(0xFF111111);

        if (isCircle && Build.VERSION.SDK_INT >= 21) {
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int sz = Math.min(view.getWidth(), view.getHeight());
                    outline.setOval(0, 0, sz, sz);
                }
            });
            setClipToOutline(true);
        }

        thumbView = new ImageView(ctx);
        thumbView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(thumbView, new LayoutParams(-1, -1));
        if (thumbUrl != null && !thumbUrl.isEmpty()) {
            ApiClient.loadImage(ctx, thumbUrl, true, bmp -> {
                if (bmp != null) thumbView.setImageBitmap(bmp);
            });
        }

        textureView = new TextureView(ctx);
        textureView.setSurfaceTextureListener(this);
        addView(textureView, new LayoutParams(-1, -1));

        loader = new Win10DotsLoaderView(ctx);
        loader.setDotColor(0xFFFFFFFF);
        int lSz = ThemeManager.dp(ctx, 32);
        addView(loader, new LayoutParams(lSz, lSz, Gravity.CENTER));

        centerPlayTv = new TextView(ctx);
        centerPlayTv.setText("▶");
        centerPlayTv.setTextSize(22);
        centerPlayTv.setTextColor(0xFFFFFFFF);
        centerPlayTv.setGravity(Gravity.CENTER);
        centerPlayTv.setBackgroundColor(0x88000000);
        int cpSz = ThemeManager.dp(ctx, 48);
        addView(centerPlayTv, new LayoutParams(cpSz, cpSz, Gravity.CENTER));
        centerPlayTv.setVisibility((isCircle || isGif) ? View.GONE : View.VISIBLE);

        badgeTv = new VolumeIconView(ctx);
        badgeTv.setMuted(true);
        badgeTv.setBackgroundColor(0x88000000);
        int bSz = ThemeManager.dp(ctx, 24);
        LayoutParams blp = new LayoutParams(bSz, bSz, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        blp.bottomMargin = ThemeManager.dp(ctx, 8);
        badgeTv.setVisibility(isCircle ? View.VISIBLE : View.GONE);
        addView(badgeTv, blp);

        if ((isCircle || isGif) && ThemeManager.shouldAutoDownload(ctx, "video", 0)) {
            ApiClient.downloadToCache(ctx, videoUrl, ".mp4", file -> {
                loader.setVisibility(View.GONE);
                if (file != null) {
                    localPath = file.getAbsolutePath();
                    tryStartMediaPlayer(true);
                } else {
                    badgeTv.setVisibility(View.GONE);
                }
            });
            setOnClickListener(v -> {
                if (isGif) {
                    if (onOpenListener != null) { onOpenListener.run(); return; }
                    Intent it = new Intent(getContext(), MediaViewerActivity.class);
                    it.putExtra("kind", "video");
                    it.putExtra("url", videoUrl);
                    if (localPath != null) it.putExtra("path", localPath);
                    if (getContext() instanceof android.app.Activity) ((android.app.Activity) getContext()).startActivityForResult(it, 102);
                    else getContext().startActivity(it);
                    return;
                }
                if (localPath == null) return;
                if (!expanded) {
                    expandCircle(true);
                    muted = false;
                    badgeTv.setMuted(false);
                    if (activeMp != null) {
                        try {
                            activeMp.setLooping(false);
                            activeMp.seekTo(0);
                            activeMp.setVolume(1f, 1f);
                            activeMp.start();
                        } catch (Exception ignored) {}
                    }
                } else {
                    shrinkBackToLoop();
                }
            });
        } else {
            loader.setVisibility(View.GONE);
            setOnClickListener(v -> {
                if (onOpenListener != null) { onOpenListener.run(); return; }
                Intent it = new Intent(getContext(), MediaViewerActivity.class);
                it.putExtra("kind", "video");
                it.putExtra("url", videoUrl);
                if (localPath != null) it.putExtra("path", localPath);
                if (msgId > 0) it.putExtra("msg_id", msgId);
                if (replyText != null) it.putExtra("reply_text", replyText);
                if (getContext() instanceof android.app.Activity) ((android.app.Activity) getContext()).startActivityForResult(it, 102);
                else getContext().startActivity(it);
            });
        }
    }

    private void expandCircle(final boolean expand) {
        expanded = expand;
        int from = getWidth() > 0 ? getWidth() : (expand ? smallSz : bigSz);
        int to = expand ? bigSz : smallSz;
        ValueAnimator va = ValueAnimator.ofInt(from, to);
        va.setDuration(220);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(anim -> {
            int val = (int) anim.getAnimatedValue();
            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp != null) {
                lp.width = val;
                lp.height = val;
                setLayoutParams(lp);
            }
            if (Build.VERSION.SDK_INT >= 21) invalidateOutline();
        });
        va.start();
    }

    private void shrinkBackToLoop() {
        if (expanded) expandCircle(false);
        muted = true;
        badgeTv.setMuted(true);
        if (activeMp != null) {
            try {
                activeMp.setLooping(true);
                activeMp.setVolume(0f, 0f);
                if (!activeMp.isPlaying()) activeMp.start();
            } catch (Exception ignored) {}
        }
    }

    private void tryStartMediaPlayer(final boolean loopMuted) {
        if (localPath == null || readySurface == null) return;
        releasePlayer();
        try {
            MediaPlayer mp = new MediaPlayer();
            activeFis = new java.io.FileInputStream(localPath);
            mp.setDataSource(activeFis.getFD());
            mp.setSurface(new Surface(readySurface));
            mp.setLooping(loopMuted);
            mp.setOnPreparedListener(m -> {
                float vol = (loopMuted && muted) ? 0f : 1f;
                try { m.setVolume(vol, vol); } catch (Exception ignored) {}
                thumbView.setVisibility(View.GONE);
                centerPlayTv.setVisibility(View.GONE);
                m.start();
            });
            mp.setOnCompletionListener(m -> {
                if (isCircle && expanded) {
                    shrinkBackToLoop();
                }
            });
            mp.prepareAsync();
            activeMp = mp;
        } catch (Exception ignored) {}
    }

    private void releasePlayer() {
        if (activeMp != null) {
            try { activeMp.stop(); } catch (Exception ignored) {}
            try { activeMp.release(); } catch (Exception ignored) {}
            activeMp = null;
        }
        if (activeFis != null) {
            try { activeFis.close(); } catch (Exception ignored) {}
            activeFis = null;
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        readySurface = surface;
        if (localPath != null && activeMp == null) {
            tryStartMediaPlayer((isCircle && !expanded) || isGif);
        }
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        readySurface = null;
        releasePlayer();
        return true;
    }
    private static class VolumeIconView extends android.view.View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private boolean muted = true;
        VolumeIconView(Context c) {
            super(c);
            p.setColor(0xFFFFFFFF);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(ThemeManager.dp(c, 1.6f));
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }
        void setMuted(boolean m) { this.muted = m; invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, cy = h / 2f, d = Math.min(w, h) * 0.28f;
            android.graphics.Path sp = new android.graphics.Path();
            sp.moveTo(cx - d * 0.85f, cy - d * 0.35f);
            sp.lineTo(cx - d * 0.35f, cy - d * 0.35f);
            sp.lineTo(cx + d * 0.15f, cy - d * 0.85f);
            sp.lineTo(cx + d * 0.15f, cy + d * 0.85f);
            sp.lineTo(cx - d * 0.35f, cy + d * 0.35f);
            sp.lineTo(cx - d * 0.85f, cy + d * 0.35f);
            sp.close();
            c.drawPath(sp, p);
            if (muted) {
                c.drawLine(cx + d * 0.42f, cy - d * 0.35f, cx + d * 0.92f, cy + d * 0.35f, p);
                c.drawLine(cx + d * 0.92f, cy - d * 0.35f, cx + d * 0.42f, cy + d * 0.35f, p);
            } else {
                android.graphics.RectF r1 = new android.graphics.RectF(cx + d * 0.15f, cy - d * 0.45f, cx + d * 0.72f, cy + d * 0.45f);
                c.drawArc(r1, -55, 110, false, p);
                android.graphics.RectF r2 = new android.graphics.RectF(cx + d * 0.25f, cy - d * 0.78f, cx + d * 1.05f, cy + d * 0.78f);
                c.drawArc(r2, -55, 110, false, p);
            }
        }
    }
}