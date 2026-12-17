package com.metrogram.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.widget.ListView;
import com.metrogram.app.util.ThemeManager;
import java.util.ArrayList;
import java.util.List;

/**
 * Hardware-accelerated Windows Phone 8 / Metro 3D Turnstile (hinged door) transition
 * plus WP8 persistent ApplicationBar button transitions.
 */
public final class MetroTurnstile {
    private static final int MAX_ITEMS = 32;

    public static final Interpolator EASE_OUT_QUINT = new Interpolator() {
        @Override
        public float getInterpolation(float t) {
            float inv = 1f - t;
            return 1f - inv * inv * inv * inv * inv;
        }
    };

    private MetroTurnstile() {}

    public static void playEnter(List<View> views, int baseDelayMs, int stepDelayMs) {
        if (views == null || views.isEmpty()) return;
        Context ctx = views.get(0).getContext();
        if (ThemeManager.isLegacyAnimations(ctx)) {
            for (View v : views) {
                if (v != null) {
                    v.setAlpha(1f);
                    v.setRotationY(0f);
                    v.setTranslationX(0f);
                }
            }
            return;
        }
        float camDist = 3200f * ctx.getResources().getDisplayMetrics().density;
        float shiftX = ThemeManager.dp(ctx, 22);
        Interpolator interp = EASE_OUT_QUINT;
        int count = Math.min(MAX_ITEMS, views.size());
        for (int i = 0; i < count; i++) {
            final View v = views.get(i);
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            boolean fromRight = (v.getTag() instanceof Boolean) && ((Boolean) v.getTag()).booleanValue();
            v.animate().cancel();
            v.setPivotX(fromRight ? Math.max(1f, v.getWidth()) : 0f);
            v.setPivotY(Math.max(1f, v.getHeight() * 0.5f));
            v.setCameraDistance(camDist);
            v.setRotationY(fromRight ? -72f : 72f);
            v.setAlpha(0f);
            v.setTranslationX(fromRight ? -shiftX : shiftX);
            v.animate()
                .rotationY(0f)
                .alpha(1f)
                .translationX(0f)
                .setDuration(420)
                .setStartDelay(baseDelayMs + Math.min(1100L, (long) i * stepDelayMs))
                .setInterpolator(interp)
                .withLayer()
                .start();
        }
    }

    public static void playExit(List<View> views, final Runnable onDone) {
        if (views == null || views.isEmpty()) {
            if (onDone != null) onDone.run();
            return;
        }
        Context ctx = views.get(0).getContext();
        if (ThemeManager.isLegacyAnimations(ctx)) {
            if (onDone != null) onDone.run();
            return;
        }
        float camDist = 3200f * ctx.getResources().getDisplayMetrics().density;
        float shiftX = -ThemeManager.dp(ctx, 14);
        AccelerateInterpolator interp = new AccelerateInterpolator(1.5f);
        int count = Math.min(MAX_ITEMS, views.size());
        long maxDelay = 0L;
        for (int i = 0; i < count; i++) {
            View v = views.get(i);
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            v.animate().cancel();
            v.setPivotX(0f);
            v.setPivotY(Math.max(1f, v.getHeight() * 0.5f));
            v.setCameraDistance(camDist);
            long d = Math.min(180L, (long) i * 14L);
            if (d > maxDelay) maxDelay = d;
            v.animate()
                .rotationY(-80f)
                .alpha(0f)
                .translationX(shiftX)
                .setDuration(220)
                .setStartDelay(d)
                .setInterpolator(interp)
                .withLayer()
                .start();
        }
        views.get(0).postDelayed(() -> {
            if (onDone != null) onDone.run();
        }, maxDelay + 225L);
    }

    private static List<View> collectBarItems(ViewGroup bar) {
        List<View> out = new ArrayList<View>();
        if (bar == null) return out;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View ch = bar.getChildAt(i);
            if (ch == null || ch.getVisibility() != View.VISIBLE) continue;
            if (ch instanceof ViewGroup && ((ViewGroup) ch).getChildCount() > 1) {
                ViewGroup row = (ViewGroup) ch;
                for (int j = 0; j < row.getChildCount(); j++) {
                    View sub = row.getChildAt(j);
                    if (sub != null && sub.getVisibility() == View.VISIBLE) out.add(sub);
                }
            } else {
                out.add(ch);
            }
        }
        return out;
    }

    public static void resetBarImmediate(final ViewGroup bar) {
        if (bar == null) return;
        bar.animate().cancel();
        bar.setTranslationY(0f);
        bar.setAlpha(1f);
        for (View v : collectBarItems(bar)) {
            v.animate().cancel();
            v.setTranslationY(0f);
            v.setAlpha(1f);
        }
    }

    public static void animateBarButtonsIn(final ViewGroup bar) {
        if (bar == null) return;
        bar.setClipChildren(true);
        bar.setClipToPadding(true);
        bar.animate().cancel();
        bar.setTranslationY(0f);
        bar.setAlpha(1f);
        final List<View> items = collectBarItems(bar);
        if (items.isEmpty()) return;
        if (ThemeManager.isLegacyAnimations(bar.getContext())) {
            for (View v : items) {
                v.animate().cancel();
                v.setTranslationY(0f);
                v.setAlpha(1f);
            }
            return;
        }
        Runnable run = () -> {
            int h = bar.getHeight() > 0 ? bar.getHeight() : ThemeManager.dp(bar.getContext(), 48);
            Interpolator interp = EASE_OUT_QUINT;
            for (int i = 0; i < items.size(); i++) {
                View v = items.get(i);
                v.animate().cancel();
                v.setTranslationY(h);
                v.setAlpha(0f);
                v.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(360)
                    .setStartDelay(i * 22L)
                    .setInterpolator(interp)
                    .withLayer()
                    .start();
            }
        };
        if (bar.getHeight() > 0) {
            run.run();
        } else {
            for (View v : items) v.setAlpha(0f);
            bar.post(run);
        }
    }

    public static void animateBarButtonsOut(final ViewGroup bar, final Runnable onDone) {
        if (bar == null || ThemeManager.isLegacyAnimations(bar.getContext())) {
            if (onDone != null) onDone.run();
            return;
        }
        bar.setClipChildren(true);
        bar.setClipToPadding(true);
        List<View> items = collectBarItems(bar);
        if (items.isEmpty()) {
            if (onDone != null) onDone.run();
            return;
        }
        int h = bar.getHeight() > 0 ? bar.getHeight() : ThemeManager.dp(bar.getContext(), 48);
        AccelerateInterpolator interp = new AccelerateInterpolator(1.5f);
        long maxDelay = 0L;
        for (int i = 0; i < items.size(); i++) {
            View v = items.get(i);
            v.animate().cancel();
            long d = i * 14L;
            if (d > maxDelay) maxDelay = d;
            v.animate()
                .translationY(h)
                .alpha(0f)
                .setDuration(160)
                .setStartDelay(d)
                .setInterpolator(interp)
                .withLayer()
                .start();
        }
        if (onDone != null) {
            bar.postDelayed(onDone, maxDelay + 165L);
        }
    }

    public static void animateBarSlideOut(final View bar, final Runnable onDone) {
        if (bar == null || ThemeManager.isLegacyAnimations(bar.getContext())) {
            if (onDone != null) onDone.run();
            return;
        }
        int h = bar.getHeight() > 0 ? bar.getHeight() : ThemeManager.dp(bar.getContext(), 48);
        bar.animate().cancel();
        bar.animate()
            .translationY(h)
            .alpha(0f)
            .setDuration(180)
            .setInterpolator(new AccelerateInterpolator(1.5f))
            .withLayer()
            .withEndAction(() -> {
                if (onDone != null) onDone.run();
            })
            .start();
    }

    public static void animateBarSlideIn(final View bar) {
        if (bar == null) return;
        if (bar instanceof ViewGroup) {
            for (View v : collectBarItems((ViewGroup) bar)) {
                v.animate().cancel();
                v.setTranslationY(0f);
                v.setAlpha(1f);
            }
        }
        if (ThemeManager.isLegacyAnimations(bar.getContext())) {
            bar.setTranslationY(0f);
            bar.setAlpha(1f);
            return;
        }
        int h = bar.getHeight() > 0 ? bar.getHeight() : ThemeManager.dp(bar.getContext(), 48);
        bar.animate().cancel();
        bar.setTranslationY(h);
        bar.setAlpha(0f);
        bar.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(360)
            .setInterpolator(EASE_OUT_QUINT)
            .withLayer()
            .start();
    }

    public static void playListRowsEnter(final ListView lv, final int baseDelayMs) {
        if (lv == null) return;
        if (ThemeManager.isLegacyAnimations(lv.getContext())) {
            lv.setAlpha(1f);
            return;
        }
        if (lv.getChildCount() > 0 && lv.getHeight() > 0) {
            lv.setAlpha(1f);
            int cnt = Math.min(MAX_ITEMS, lv.getChildCount());
            for (int i = 0; i < cnt; i++) {
                View ch = lv.getChildAt(i);
                if (ch != null) ch.setAlpha(0f);
            }
            lv.post(() -> triggerRows(lv, baseDelayMs));
            return;
        }
        lv.setAlpha(0f);
        final boolean[] done = {false};
        lv.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                if (done[0]) {
                    lv.getViewTreeObserver().removeOnPreDrawListener(this);
                    return true;
                }
                if (lv.getChildCount() > 0 && lv.getHeight() > 0) {
                    done[0] = true;
                    lv.getViewTreeObserver().removeOnPreDrawListener(this);
                    lv.setAlpha(1f);
                    triggerRows(lv, baseDelayMs);
                    return false;
                }
                return true;
            }
        });
        lv.postDelayed(() -> {
            if (!done[0]) {
                done[0] = true;
                lv.setAlpha(1f);
                if (lv.getChildCount() > 0) triggerRows(lv, baseDelayMs);
            }
        }, 260);
    }

    private static void triggerRows(ListView lv, int baseDelayMs) {
        int cnt = Math.min(MAX_ITEMS, lv.getChildCount());
        if (cnt <= 0) return;
        List<View> rows = new ArrayList<View>(cnt);
        for (int i = 0; i < cnt; i++) {
            View ch = lv.getChildAt(i);
            if (ch != null) rows.add(ch);
        }
        playEnter(rows, baseDelayMs, 48);
    }
}
