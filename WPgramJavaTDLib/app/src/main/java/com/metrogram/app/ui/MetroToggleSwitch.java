package com.metrogram.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.metrogram.app.util.ThemeManager;

public class MetroToggleSwitch extends LinearLayout {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(MetroToggleSwitch view, boolean isChecked);
    }

    private boolean checked = false;
    private float thumbFrac = 0f;
    private final TextView labelTv;
    private final SwitchTrack trackView;
    private OnCheckedChangeListener listener;

    public MetroToggleSwitch(Context ctx, String label) {
        super(ctx);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(0, ThemeManager.dp(ctx, 10), 0, ThemeManager.dp(ctx, 10));

        labelTv = new TextView(ctx);
        labelTv.setText(label);
        labelTv.setTextSize(16);
        labelTv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        labelTv.setTextColor(ThemeManager.textColor(ctx));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, -2, 1f);
        llp.rightMargin = ThemeManager.dp(ctx, 12);
        addView(labelTv, llp);

        trackView = new SwitchTrack(ctx);
        addView(trackView, new LinearLayout.LayoutParams(ThemeManager.dp(ctx, 50), ThemeManager.dp(ctx, 24)));

        setOnClickListener(v -> setChecked(!checked, true));
    }

    public void setTextSize(float sp) { labelTv.setTextSize(sp); }
    public void setTextColor(int c) { labelTv.setTextColor(c); }
    public boolean isChecked() { return checked; }

    public void setChecked(boolean ch) {
        setChecked(ch, false);
    }

    private void setChecked(boolean ch, boolean notify) {
        if (this.checked == ch) return;
        this.checked = ch;
        ValueAnimator va = ValueAnimator.ofFloat(thumbFrac, ch ? 1f : 0f);
        va.setDuration(140);
        va.addUpdateListener(a -> {
            thumbFrac = (float) a.getAnimatedValue();
            trackView.invalidate();
        });
        va.start();
        if (notify && listener != null) listener.onCheckedChanged(this, checked);
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        this.listener = l;
    }

    private class SwitchTrack extends View {
        private final Paint borderP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbP = new Paint(Paint.ANTI_ALIAS_FLAG);

        SwitchTrack(Context ctx) {
            super(ctx);
            borderP.setStyle(Paint.Style.STROKE);
            borderP.setStrokeWidth(ThemeManager.dp(ctx, 2));
            fillP.setStyle(Paint.Style.FILL);
            thumbP.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Context ctx = getContext();
            int txtCol = ThemeManager.textColor(ctx);
            int accCol = ThemeManager.getAccentColor(ctx);
            int pad = ThemeManager.dp(ctx, 3);

            borderP.setColor(txtCol);
            fillP.setColor(accCol);
            thumbP.setColor(txtCol);

            // Inner accent fill when checked
            if (thumbFrac > 0.05f) {
                fillP.setAlpha((int) (255 * thumbFrac));
                c.drawRect(pad, pad, w - pad, h - pad, fillP);
            }
            // Crisp WP8 outer rectangular border
            float bw = borderP.getStrokeWidth() / 2f;
            c.drawRect(bw, bw, w - bw, h - bw, borderP);

            // Rectangular sliding thumb
            float tw = ThemeManager.dp(ctx, 11);
            float x = thumbFrac * (w - tw);
            c.drawRect(x, 0, x + tw, h, thumbP);
        }
    }
}
