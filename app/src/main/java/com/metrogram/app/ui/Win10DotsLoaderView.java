package com.metrogram.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;
import com.metrogram.app.util.ThemeManager;

public class Win10DotsLoaderView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = 0f;
    private ValueAnimator animator;

    public Win10DotsLoaderView(Context context) {
        super(context);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ThemeManager.textColor(context));
    }

    public void setDotColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(2400);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(anim -> {
                progress = (float) anim.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    private static float win10Ease(float t) {
        // Win10 boot ring: fast through bottom/sides, bunches smoothly at top
        return (float) (t + 0.32 * Math.sin(2.0 * Math.PI * t) / (2.0 * Math.PI) * 3.0);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w / 2f;
        float cy = h / 2f;
        float size = Math.min(w, h);
        float radius = Math.max(ThemeManager.dp(getContext(), 9f), size * 0.36f);
        float dotR = Math.max(ThemeManager.dp(getContext(), 2.2f), radius * 0.19f);

        for (int i = 0; i < 5; i++) {
            float t = progress - i * 0.065f;
            if (t < 0f) t += 1f;
            // Visible for 82% of cycle, brief fade at 0.82..1.0
            float alpha = 1f;
            if (t > 0.80f) {
                alpha = Math.max(0f, 1f - (t - 0.80f) / 0.14f);
            } else if (t < 0.06f) {
                alpha = t / 0.06f;
            }
            if (alpha <= 0.02f) continue;

            float eased = (t / 0.90f);
            // Smooth Win10 circular easing (two turns per cycle)
            double angle = -Math.PI / 2.0 + 2.0 * Math.PI * (eased - 0.16 * Math.sin(2.0 * Math.PI * eased));
            float dx = (float) (cx + radius * Math.cos(angle));
            float dy = (float) (cy + radius * Math.sin(angle));

            paint.setAlpha((int) (255 * alpha));
            canvas.drawCircle(dx, dy, dotR, paint);
        }
    }
}
