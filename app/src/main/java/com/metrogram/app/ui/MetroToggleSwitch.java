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
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;

public class MetroToggleSwitch extends LinearLayout {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(MetroToggleSwitch view, boolean isChecked);
    }

    private boolean checked = false;
    private boolean hasCustomSubtitle = false;
    private float thumbFrac = 0f;
    private final TextView labelTv;
    private final TextView subTv;
    private final LinearLayout textCol;
    private final SwitchTrack trackView;
    private OnCheckedChangeListener listener;
    private OnClickListener bodyClickListener;

    public MetroToggleSwitch(Context ctx, String label) {
        super(ctx);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.BOTTOM);
        setPadding(0, ThemeManager.dp(ctx, 10), 0, ThemeManager.dp(ctx, 12));

        textCol = new LinearLayout(ctx);
        textCol.setOrientation(VERTICAL);

        labelTv = new TextView(ctx);
        labelTv.setText(label);
        labelTv.setTextSize(ThemeManager.sp(ctx, 13.5f));
        labelTv.setTypeface(ThemeManager.uiTypeface(ctx));
        labelTv.setTextColor(ThemeManager.subTextColor(ctx));
        textCol.addView(labelTv);

        subTv = new TextView(ctx);
        subTv.setTextSize(ThemeManager.sp(ctx, 21));
        subTv.setTypeface(ThemeManager.lightTypeface());
        subTv.setTextColor(ThemeManager.textColor(ctx));
        subTv.setIncludeFontPadding(false);
        subTv.setPadding(0, ThemeManager.dp(ctx, 2), 0, 0);
        subTv.setText(Strings.isEn(ctx) ? "Off" : "Выкл");
        subTv.setVisibility(VISIBLE);
        textCol.addView(subTv);

        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, -2, 1f);
        llp.rightMargin = ThemeManager.dp(ctx, 14);
        addView(textCol, llp);

        trackView = new SwitchTrack(ctx);
        LinearLayout trackWrap = new LinearLayout(ctx);
        trackWrap.setGravity(Gravity.BOTTOM | Gravity.RIGHT);
        trackWrap.setPadding(ThemeManager.dp(ctx, 8), ThemeManager.dp(ctx, 4), 0, ThemeManager.dp(ctx, 2));
        trackWrap.addView(trackView, new LinearLayout.LayoutParams(ThemeManager.dp(ctx, 58), ThemeManager.dp(ctx, 26)));
        addView(trackWrap);

        setOnClickListener(v -> setChecked(!checked, true));
        trackWrap.setOnClickListener(v -> setChecked(!checked, true));
        MetroTilt.attach(this);
    }

    public void setOnBodyClickListener(OnClickListener l) {
        this.bodyClickListener = l;
        if (l != null) {
            textCol.setOnClickListener(v -> bodyClickListener.onClick(this));
            setOnClickListener(null);
            setClickable(false);
        } else {
            textCol.setOnClickListener(null);
            textCol.setClickable(false);
            setOnClickListener(v -> setChecked(!checked, true));
        }
    }

    public void setTextSize(float sp) { labelTv.setTextSize(sp); }
    public void setTextColor(int c) { labelTv.setTextColor(c); }
    public void setSubtitle(String sub) {
        if (sub == null || sub.isEmpty()) {
            hasCustomSubtitle = false;
            updateStateLabel();
        } else {
            hasCustomSubtitle = true;
            subTv.setTextSize(ThemeManager.sp(getContext(), 13));
            subTv.setTypeface(ThemeManager.uiTypeface(getContext()));
            subTv.setTextColor(ThemeManager.subTextColor(getContext()));
            subTv.setText(sub);
            subTv.setVisibility(VISIBLE);
        }
    }

    private void updateStateLabel() {
        if (hasCustomSubtitle) return;
        boolean en = Strings.isEn(getContext());
        subTv.setTextSize(ThemeManager.sp(getContext(), 21));
        subTv.setTypeface(ThemeManager.lightTypeface());
        subTv.setTextColor(ThemeManager.textColor(getContext()));
        subTv.setText(checked ? (en ? "On" : "Вкл") : (en ? "Off" : "Выкл"));
        subTv.setVisibility(VISIBLE);
    }
    public boolean isChecked() { return checked; }

    public void setChecked(boolean ch) {
        setChecked(ch, false);
    }

    private void setChecked(boolean ch, boolean notify) {
        if (this.checked == ch) return;
        this.checked = ch;
        updateStateLabel();
        ValueAnimator va = ValueAnimator.ofFloat(thumbFrac, ch ? 1f : 0f);
        va.setDuration(160);
        va.setInterpolator(MetroTurnstile.BROCKMANN_OUT_EXPO);
        va.addUpdateListener(a -> {
            thumbFrac = (float) a.getAnimatedValue();
            trackView.invalidate();
        });
        va.start();
        if (notify) {
            WpSoundHelper.playUiToggle(getContext(), checked);
            if (listener != null) listener.onCheckedChanged(this, checked);
        }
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

            // Clean background track inside outer border
            int bgCol = ThemeManager.bgColor(ctx);
            fillP.setColor(bgCol);
            fillP.setAlpha(255);
            c.drawRect(0, 0, w, h, fillP);

            // Inner accent fill separated by crisp WP8 inner frame gap
            if (thumbFrac > 0.05f) {
                fillP.setColor(accCol);
                fillP.setAlpha((int) (255 * thumbFrac));
                c.drawRect(pad, pad, w - pad, h - pad, fillP);
            }
            // Crisp WP8 outer rectangular border
            float bw = borderP.getStrokeWidth() / 2f;
            c.drawRect(bw, bw, w - bw, h - bw, borderP);

            // Solid rectangular sliding thumb flush with left (Off) or right (On) edge
            float tw = ThemeManager.dp(ctx, 13);
            float x = thumbFrac * (w - tw);
            c.drawRect(x, 0, x + tw, h, thumbP);
        }
    }
}
