package com.metrogram.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.util.List;

public class MetroAudioPlayerView extends LinearLayout implements MetroAudioManager.Listener {
    private final String audioUrl;
    private final String label;
    private String artist = "";
    private final MetroPlayCircle playBtn;
    private final Win10DotsLoaderView loadingRing;
    private final TextView titleTv;
    private final TextView statusTv;
    private final View progressFill;
    private String defaultStatus = (Strings.isEn(getContext()) ? "Voice / Audio" : "Голосовое / Аудио");
    private List<MetroAudioManager.Track> queue;
    private int queueIndex = 0;

    public MetroAudioPlayerView(Context ctx, String audioUrl, String label, boolean isOut) {
        this(ctx, audioUrl, label, isOut, false);
    }

    public MetroAudioPlayerView(Context ctx, String audioUrl, String label, boolean isOut, boolean fullWidth) {
        super(ctx);
        this.audioUrl = audioUrl != null ? audioUrl : "";
        this.label = (label == null || label.isEmpty()) ? (Strings.isEn(getContext()) ? "Voice message" : "Голосовое сообщение") : label;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(0, ThemeManager.dp(ctx, 4), 0, ThemeManager.dp(ctx, 4));

        int fg = isOut ? 0xFFFFFFFF : ThemeManager.textColor(ctx);
        int acc = isOut ? 0xFFFFFFFF : ThemeManager.getAccentColor(ctx);

        int bSz = ThemeManager.dp(ctx, 36);
        playBtn = new MetroPlayCircle(ctx, fg);
        LayoutParams blp = new LayoutParams(bSz, bSz);
        blp.rightMargin = ThemeManager.dp(ctx, 10);
        addView(playBtn, blp);

        LinearLayout meta = new LinearLayout(ctx);
        meta.setOrientation(VERTICAL);

        titleTv = new TextView(ctx);
        titleTv.setText(this.label);
        titleTv.setTextSize(13.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setTextColor(fg);
        meta.addView(titleTv);

        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(HORIZONTAL);
        track.setBackgroundColor(isOut ? 0x44FFFFFF : 0x33888888);
        LayoutParams tlp = new LayoutParams(-1, ThemeManager.dp(ctx, 3));
        tlp.topMargin = ThemeManager.dp(ctx, 4);
        tlp.bottomMargin = ThemeManager.dp(ctx, 3);

        progressFill = new View(ctx);
        progressFill.setBackgroundColor(acc);
        track.addView(progressFill, new LayoutParams(0, -1));
        meta.addView(track, tlp);

        LinearLayout statusRow = new LinearLayout(ctx);
        statusRow.setOrientation(HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);

        loadingRing = new Win10DotsLoaderView(ctx);
        loadingRing.setDotColor(fg);
        loadingRing.setVisibility(View.GONE);
        int rSz = ThemeManager.dp(ctx, 18);
        LayoutParams rlp = new LayoutParams(rSz, rSz);
        rlp.rightMargin = ThemeManager.dp(ctx, 6);
        statusRow.addView(loadingRing, rlp);

        statusTv = new TextView(ctx);
        statusTv.setText(defaultStatus);
        statusTv.setTextSize(11);
        statusTv.setTextColor(isOut ? 0xCCFFFFFF : ThemeManager.subTextColor(ctx));
        statusRow.addView(statusTv);

        meta.addView(statusRow);
        addView(meta, fullWidth ? new LayoutParams(0, -2, 1f) : new LayoutParams(ThemeManager.dp(ctx, 175), -2));
        setOnClickListener(v -> togglePlay());
        syncUi();
    }

    public void setArtist(String artist) {
        this.artist = artist != null ? artist : "";
    }

    public void setQueue(List<MetroAudioManager.Track> queue, int index) {
        this.queue = queue;
        this.queueIndex = index;
    }

    public void setDefaultStatus(String s) {
        if (s != null && !s.isEmpty()) {
            this.defaultStatus = s;
            syncUi();
        }
    }

    public static void stopPlayback() {
        MetroAudioManager.stop(null);
    }

    private void togglePlay() {
        if (queue != null && !queue.isEmpty()) {
            MetroAudioManager.playQueue(getContext(), queue, queueIndex);
        } else {
            MetroAudioManager.playSingle(getContext(), audioUrl, label, artist);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        MetroAudioManager.addListener(this);
        syncUi();
    }

    @Override
    protected void onDetachedFromWindow() {
        MetroAudioManager.removeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onAudioStateChanged() {
        syncUi();
    }

    private void syncUi() {
        boolean isThis = !audioUrl.isEmpty() && audioUrl.equals(MetroAudioManager.getActiveUrl());
        if (!isThis) {
            loadingRing.setVisibility(View.GONE);
            statusTv.setVisibility(View.VISIBLE);
            playBtn.setPlaying(false);
            statusTv.setText(defaultStatus);
            if (progressFill.getLayoutParams() != null && progressFill.getLayoutParams().width != 0) {
                progressFill.getLayoutParams().width = 0;
                progressFill.requestLayout();
            }
            return;
        }
        boolean ld = MetroAudioManager.isLoading();
        boolean pl = MetroAudioManager.isPlaying();
        boolean ps = MetroAudioManager.isPaused();
        loadingRing.setVisibility(ld ? View.VISIBLE : View.GONE);
        statusTv.setVisibility(ld ? View.GONE : View.VISIBLE);
        playBtn.setPlaying(pl);
        if (pl || ps) {
            int pos = MetroAudioManager.getCurrentPositionMs() / 1000;
            int dur = Math.max(1, MetroAudioManager.getDurationMs() / 1000);
            statusTv.setText(MetroAudioManager.fmtSec(pos) + " / " + MetroAudioManager.fmtSec(dur));
            float frac = Math.min(1f, (float) MetroAudioManager.getCurrentPositionMs() / Math.max(1, MetroAudioManager.getDurationMs()));
            LinearLayout parent = (LinearLayout) progressFill.getParent();
            int pw = parent.getWidth();
            if (pw > 0) {
                progressFill.getLayoutParams().width = Math.max(2, Math.round(pw * frac));
                progressFill.requestLayout();
            }
        } else {
            String err = MetroAudioManager.getErrorText();
            statusTv.setText(!err.isEmpty() ? err : defaultStatus);
        }
    }

    private static class MetroPlayCircle extends View {
        private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean isPlaying = false;

        MetroPlayCircle(Context ctx, int color) {
            super(ctx);
            strokeP.setStyle(Paint.Style.STROKE);
            strokeP.setStrokeWidth(ThemeManager.dp(ctx, 1.8f));
            strokeP.setColor(color);
            fillP.setStyle(Paint.Style.FILL);
            fillP.setColor(color);
        }

        void setPlaying(boolean p) {
            isPlaying = p;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - ThemeManager.dp(getContext(), 2f);
            c.drawCircle(cx, cy, r, strokeP);
            float d = r * 0.42f;
            if (isPlaying) {
                float bw = Math.max(2f, d * 0.34f);
                c.drawRect(cx - d * 0.55f, cy - d * 0.65f, cx - d * 0.55f + bw, cy + d * 0.65f, fillP);
                c.drawRect(cx + d * 0.55f - bw, cy - d * 0.65f, cx + d * 0.55f, cy + d * 0.65f, fillP);
            } else {
                Path p = new Path();
                p.moveTo(cx - d * 0.42f, cy - d * 0.68f);
                p.lineTo(cx + d * 0.72f, cy);
                p.lineTo(cx - d * 0.42f, cy + d * 0.68f);
                p.close();
                c.drawPath(p, fillP);
            }
        }
    }
}
