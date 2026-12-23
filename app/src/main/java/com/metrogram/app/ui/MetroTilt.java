package com.metrogram.app.ui;

import android.content.Context;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import com.metrogram.app.util.ThemeManager;

/**
 * Subtle Windows Phone 8 / Metro Tilt Effect (touch press + Samsung Air View / hover).
 * Tilts strictly around the opposite side of the touch point so the pressed corner/edge dips gently
 * with NO uniform shrink/scale effect. Non-consuming listeners (always return false).
 */
public final class MetroTilt {
    private static final float MAX_TILT_DEG = 4.5f;
    private static final float HOVER_FACTOR = 0.55f;

    private MetroTilt() {}

    public static void attach(final View v) {
        if (v == null) return;
        final float camDist = 2600f * v.getResources().getDisplayMetrics().density;
        v.setCameraDistance(camDist);

        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent ev) {
                Context ctx = view.getContext();
                if (ThemeManager.isLegacyAnimations(ctx)) return false;
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    applyTilt(view, ev.getX(), ev.getY(), 1f, 95);
                } else if (action == MotionEvent.ACTION_MOVE) {
                    applyTilt(view, ev.getX(), ev.getY(), 1f, 55);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    resetTilt(view, 190);
                }
                return false;
            }
        });

        // Samsung Air View / finger hover / S Pen hover support
        v.setOnHoverListener(new View.OnHoverListener() {
            @Override
            public boolean onHover(View view, MotionEvent ev) {
                Context ctx = view.getContext();
                if (ThemeManager.isLegacyAnimations(ctx)) return false;
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_HOVER_ENTER || action == MotionEvent.ACTION_HOVER_MOVE) {
                    applyTilt(view, ev.getX(), ev.getY(), HOVER_FACTOR, 75);
                } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                    resetTilt(view, 170);
                }
                return false;
            }
        });
    }

    private static void applyTilt(View v, float x, float y, float intensity, int durMs) {
        int w = v.getWidth();
        int h = v.getHeight();
        if (w <= 0 || h <= 0) return;

        // Clamp finger position inside the view
        float cx = Math.max(0f, Math.min(w, x));
        float cy = Math.max(0f, Math.min(h, y));

        // Pivot on the OPPOSITE side of the finger so the exact pressed area dips back
        v.setPivotX(w - cx);
        v.setPivotY(h - cy);

        // Normalized -1..+1 from center
        float nx = (cx / w) * 2f - 1f;
        float ny = (cy / h) * 2f - 1f;

        float maxDeg = (w > h * 3) ? (MAX_TILT_DEG * 0.58f) : MAX_TILT_DEG;
        float rotX = -ny * maxDeg * intensity;
        float rotY = nx * maxDeg * intensity;

        v.animate().cancel();
        v.animate()
            .rotationX(rotX)
            .rotationY(rotY)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(durMs)
            .setInterpolator(MetroTurnstile.BROCKMANN_OUT_EXPO)
            .start();
    }

    private static void resetTilt(View v, int durMs) {
        v.animate().cancel();
        android.view.ViewPropertyAnimator anim = v.animate()
            .rotationX(0f)
            .rotationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(durMs)
            .setInterpolator(MetroTurnstile.BROCKMANN_OUT_EXPO);
        if (Build.VERSION.SDK_INT >= 23) {
            anim.withLayer();
        }
        anim.start();
    }
}
