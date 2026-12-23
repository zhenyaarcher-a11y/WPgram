package com.metrogram.app.ui;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import com.metrogram.app.util.ThemeManager;

public class SwipeBackActivity extends Activity {
    private float swSx, swSy;
    protected float swLastDx;
    protected boolean swActive = false;
    private boolean swBlockedByHScroll = false;
    private View swipeRootView, swipeDimView;
    private ImageView swipeClearIv, swipeBackdropIv;
    private boolean backdropPopped = false;
    private ThemeManager.BackdropPair myBackdrop = null;
    private boolean finishedBySwipe = false;
    private boolean turnstileClosing = false;
    private boolean launchingChild = false;
    private boolean skipNextResumeBarAnim = false;

    protected boolean isSwipeBackEnabled() {
        return true;
    }

    protected boolean isTurnstileContentEnabled() {
        return true;
    }

    protected ViewGroup getPersistentBottomBar() {
        return null;
    }

    protected void onSwipeBackStart() {}

    protected boolean isSwipeBlockedForTouch(float rawX, float rawY) {
        return isTouchInsideHScroll(findViewById(android.R.id.content), rawX, rawY);
    }

    private boolean isTouchInsideHScroll(View v, float rawX, float rawY) {
        if (v == null || v.getVisibility() != View.VISIBLE) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        if (rawX < loc[0] || rawX > loc[0] + v.getWidth() || rawY < loc[1] || rawY > loc[1] + v.getHeight()) {
            return false;
        }
        if (v instanceof HorizontalScrollView) {
            return v.canScrollHorizontally(1) || v.canScrollHorizontally(-1);
        }
        if (v instanceof MetroPivotView && rawX > ThemeManager.dp(this, 36)) {
            return true;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (isTouchInsideHScroll(vg.getChildAt(i), rawX, rawY)) return true;
            }
        }
        return false;
    }

    @Override
    public void setContentView(View view) {
        if (!isSwipeBackEnabled()) {
            super.setContentView(view);
            return;
        }
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(ThemeManager.bgColor(this));
        ThemeManager.BackdropPair bp = ThemeManager.peekBackdropPair();
        myBackdrop = bp;

        swipeClearIv = new ImageView(this);
        swipeClearIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (bp != null) swipeClearIv.setImageBitmap(bp.sharp);
        swipeClearIv.setVisibility(View.GONE);
        wrap.addView(swipeClearIv, new FrameLayout.LayoutParams(-1, -1));

        swipeBackdropIv = new ImageView(this);
        swipeBackdropIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (bp != null) swipeBackdropIv.setImageBitmap(bp.blurred);
        swipeBackdropIv.setVisibility(View.GONE);
        wrap.addView(swipeBackdropIv, new FrameLayout.LayoutParams(-1, -1));

        swipeDimView = new View(this);
        swipeDimView.setBackgroundColor(0x66000000);
        swipeDimView.setVisibility(View.GONE);
        wrap.addView(swipeDimView, new FrameLayout.LayoutParams(-1, -1));

        swipeRootView = view;
        wrap.addView(view, new FrameLayout.LayoutParams(-1, -1));
        super.setContentView(wrap);
        playTurnstileIn(view);
    }

    private boolean isAncestor(View parent, View target) {
        if (parent == null || target == null) return false;
        android.view.ViewParent vp = target.getParent();
        while (vp instanceof View) {
            if (vp == parent) return true;
            vp = vp.getParent();
        }
        return false;
    }

    private void collectTurnstileTargets(View root, java.util.List<View> out) {
        collectTurnstileTargets(root, out, 0);
    }

    private void collectTurnstileTargets(View root, java.util.List<View> out, int depth) {
        if (root == null || out.size() >= 32) return;
        ViewGroup pb = getPersistentBottomBar();
        if (pb != null && root == pb) return;
        if (root instanceof android.widget.ScrollView) {
            ViewGroup sv = (ViewGroup) root;
            if (sv.getChildCount() > 0) collectTurnstileTargets(sv.getChildAt(0), out, depth);
            return;
        }
        if (root instanceof ViewGroup
                && !(root instanceof android.widget.ListView)
                && !(root instanceof android.widget.GridView)
                && !(root instanceof MetroToggleSwitch)
                && !(root instanceof MetroBubbleLayout)
                && depth < 3) {
            ViewGroup vg = (ViewGroup) root;
            int cnt = vg.getChildCount();
            if (cnt == 1 && vg.getChildAt(0) instanceof ViewGroup) {
                collectTurnstileTargets(vg.getChildAt(0), out, depth + 1);
                return;
            }
            for (int i = 0; i < cnt && out.size() < 32; i++) {
                View ch = vg.getChildAt(i);
                if (ch.getVisibility() != View.VISIBLE) continue;
                if (pb != null && ch == pb) continue;
                if (pb != null && isAncestor(ch, pb)) {
                    collectTurnstileTargets(ch, out, depth + 1);
                } else if (ch instanceof android.widget.ScrollView
                        || (ch instanceof android.widget.LinearLayout
                            && ((android.widget.LinearLayout) ch).getOrientation() == android.widget.LinearLayout.VERTICAL
                            && ((ViewGroup) ch).getChildCount() > 1
                            && (depth == 0 && i > 0 || ch.getHeight() > ch.getResources().getDisplayMetrics().heightPixels / 2))) {
                    collectTurnstileTargets(ch, out, depth + 1);
                } else {
                    out.add(ch);
                }
            }
        } else {
            out.add(root);
        }
    }

    private void setPreLayoutTargetsAlpha(View root, ViewGroup pb, float alpha) {
        if (pb == null) {
            root.setAlpha(alpha);
            return;
        }
        root.setAlpha(1f);
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View ch = vg.getChildAt(i);
                if (ch == pb || isAncestor(ch, pb)) {
                    ch.setAlpha(1f);
                } else {
                    ch.setAlpha(alpha);
                }
            }
        }
    }

    protected void playTurnstileIn(final View root) {
        final ViewGroup pb = getPersistentBottomBar();
        if (pb != null) {
            skipNextResumeBarAnim = true;
            MetroTurnstile.animateBarButtonsIn(pb);
        }
        if (root == null || getParent() != null || !isTurnstileContentEnabled() || ThemeManager.isLegacyAnimations(this)) {
            if (root != null) setPreLayoutTargetsAlpha(root, pb, 1f);
            return;
        }
        if (root.getHeight() > 0 && root.getWidth() > 0) {
            setPreLayoutTargetsAlpha(root, pb, 1f);
            java.util.List<View> targets = new java.util.ArrayList<View>();
            collectTurnstileTargets(root, targets);
            if (getIntent() != null && getIntent().getBooleanExtra("from_continuum", false) && targets.size() > 1) {
                View hdr = targets.remove(0);
                if (hdr != null) { hdr.setAlpha(1f); hdr.setRotationY(0f); hdr.setTranslationX(0f); }
            }
            if (targets.isEmpty()) targets.add(root);
            MetroTurnstile.playEnter(targets, 16, 60);
            return;
        }
        setPreLayoutTargetsAlpha(root, pb, 0f);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (root.getHeight() <= 0 || root.getWidth() <= 0) return;
                root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                setPreLayoutTargetsAlpha(root, pb, 1f);
                java.util.List<View> targets = new java.util.ArrayList<View>();
                collectTurnstileTargets(root, targets);
                if (getIntent() != null && getIntent().getBooleanExtra("from_continuum", false) && targets.size() > 1) {
                    View hdr = targets.remove(0);
                    if (hdr != null) { hdr.setAlpha(1f); hdr.setRotationY(0f); hdr.setTranslationX(0f); }
                }
                if (targets.isEmpty()) targets.add(root);
                MetroTurnstile.playEnter(targets, 16, 60);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        launchingChild = false;
        boolean fromSwipe = ThemeManager.returningFromSwipe;
        ThemeManager.returningFromSwipe = false;
        ViewGroup pb = getPersistentBottomBar();
        if (pb != null && getParent() == null) {
            if (skipNextResumeBarAnim) {
                skipNextResumeBarAnim = false;
            } else if (!ThemeManager.lastScreenHadBottomBar) {
                MetroTurnstile.animateBarSlideIn(pb);
            } else if (fromSwipe) {
                MetroTurnstile.resetBarImmediate(pb);
            } else {
                MetroTurnstile.animateBarButtonsIn(pb);
            }
            ThemeManager.lastScreenHadBottomBar = true;
        }
        if (ThemeManager.pendingResumeTurnstile && getParent() == null && !ThemeManager.isLegacyAnimations(this)) {
            ThemeManager.pendingResumeTurnstile = false;
            playTurnstileIn(swipeRootView);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!isSwipeBackEnabled() || swipeRootView == null) {
            return super.dispatchTouchEvent(ev);
        }
        View content = swipeRootView;
        int sw = getResources().getDisplayMetrics().widthPixels;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                swSx = ev.getRawX();
                swSy = ev.getRawY();
                swLastDx = 0;
                swActive = false;
                swBlockedByHScroll = isSwipeBlockedForTouch(swSx, swSy);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = ev.getRawX() - swSx;
                float dy = ev.getRawY() - swSy;
                if (!swActive && !swBlockedByHScroll && dx > ThemeManager.dp(this, 22) && Math.abs(dx) > Math.abs(dy) * 1.45f) {
                    swActive = true;
                    onSwipeBackStart();
                    MotionEvent cancel = MotionEvent.obtain(ev);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    content.animate().cancel();
                    if (swipeClearIv != null) swipeClearIv.animate().cancel();
                    if (swipeBackdropIv != null) swipeBackdropIv.animate().cancel();
                    if (swipeDimView != null) swipeDimView.animate().cancel();
                    ThemeManager.BackdropPair bp = (myBackdrop != null && myBackdrop.blurred != null && !myBackdrop.blurred.isRecycled()) ? myBackdrop : ThemeManager.peekBackdropPair();
                    if (bp != null) {
                        if (swipeClearIv != null) { swipeClearIv.setImageBitmap(bp.sharp); swipeClearIv.setAlpha(1f); swipeClearIv.setVisibility(View.VISIBLE); }
                        if (swipeBackdropIv != null) { swipeBackdropIv.setImageBitmap(bp.blurred); swipeBackdropIv.setAlpha(1f); swipeBackdropIv.setVisibility(View.VISIBLE); }
                    }
                    if (swipeDimView != null) { swipeDimView.setAlpha(1f); swipeDimView.setVisibility(View.VISIBLE); }
                }
                if (swActive) {
                    swLastDx = Math.max(0, dx);
                    content.setTranslationX(swLastDx);
                    float prog = Math.min(1f, swLastDx / Math.max(1f, (float) sw));
                    if (swipeClearIv != null) swipeClearIv.setTranslationX(-sw * 0.16f * (1f - prog));
                    if (swipeBackdropIv != null) {
                        swipeBackdropIv.setTranslationX(-sw * 0.16f * (1f - prog));
                        swipeBackdropIv.setAlpha(Math.max(0f, 1f - prog * 1.4f));
                    }
                    if (swipeDimView != null) swipeDimView.setAlpha(1f - prog);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (swActive) {
                    swActive = false;
                    if (swLastDx > sw * 0.25f) {
                        finishedBySwipe = true;
                        ThemeManager.returningFromSwipe = true;
                        if (swipeClearIv != null) swipeClearIv.animate().translationX(0).setDuration(160).start();
                        if (swipeBackdropIv != null) swipeBackdropIv.animate().translationX(0).alpha(0f).setDuration(160).start();
                        if (swipeDimView != null) swipeDimView.animate().alpha(0f).setDuration(160).start();
                        content.animate().translationX(sw).setDuration(160).withEndAction(() -> {
                            if (!backdropPopped) { backdropPopped = true; ThemeManager.removeBackdrop(myBackdrop); }
                            finish();
                            overridePendingTransition(0, 0);
                        }).start();
                    } else {
                        if (swipeClearIv != null) swipeClearIv.animate().translationX(-sw * 0.16f).setDuration(180).start();
                        if (swipeBackdropIv != null) swipeBackdropIv.animate().translationX(-sw * 0.16f).alpha(1f).setDuration(180).start();
                        if (swipeDimView != null) swipeDimView.animate().alpha(1f).setDuration(180).start();
                        content.animate().translationX(0).setDuration(180).withEndAction(() -> {
                            if (!swActive && !finishedBySwipe) {
                                if (swipeClearIv != null) swipeClearIv.setVisibility(View.GONE);
                                if (swipeBackdropIv != null) swipeBackdropIv.setVisibility(View.GONE);
                                if (swipeDimView != null) swipeDimView.setVisibility(View.GONE);
                            }
                        }).start();
                    }
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void startActivityForResult(android.content.Intent intent, int requestCode, android.os.Bundle options) {
        String cls = (intent != null && intent.getComponent() != null) ? intent.getComponent().getClassName() : "";
        boolean internal = intent != null && intent.getComponent() != null && getPackageName().equals(intent.getComponent().getPackageName());
        boolean targetHasBar = cls.endsWith(".ChatActivity") || cls.endsWith(".ChatInfoActivity") || cls.endsWith(".MediaViewerActivity") || cls.endsWith(".ReportBugActivity");
        ViewGroup pb = getPersistentBottomBar();
        if (internal && pb != null && getParent() == null && !ThemeManager.isLegacyAnimations(this) && !launchingChild) {
            launchingChild = true;
            ThemeManager.captureBackdrop(this);
            ThemeManager.lastScreenHadBottomBar = targetHasBar;
            Runnable launch = () -> {
                SwipeBackActivity.super.startActivityForResult(intent, requestCode, options);
                overridePendingTransition(0, 0);
            };
            if (targetHasBar) {
                MetroTurnstile.animateBarButtonsOut(pb, launch);
            } else {
                MetroTurnstile.animateBarSlideOut(pb, launch);
            }
            return;
        }
        ThemeManager.captureBackdrop(this);
        if (internal) ThemeManager.lastScreenHadBottomBar = targetHasBar;
        super.startActivityForResult(intent, requestCode, options);
        if (internal) {
            overridePendingTransition(0, 0);
        }
    }

    @Override
    public void finish() {
        ViewGroup pb = getPersistentBottomBar();
        if (pb == null) {
            ThemeManager.lastScreenHadBottomBar = false;
        }
        if (!finishedBySwipe && !turnstileClosing && swipeRootView != null && isSwipeBackEnabled() && getParent() == null) {
            if (!isTurnstileContentEnabled()) {
                if (pb != null && !ThemeManager.isLegacyAnimations(this)) {
                    turnstileClosing = true;
                    MetroTurnstile.animateBarButtonsOut(pb, () -> {
                        ThemeManager.pendingResumeTurnstile = true;
                        ensureMainBehindIfTaskRoot();
                        SwipeBackActivity.super.finish();
                        overridePendingTransition(0, 0);
                    });
                    return;
                }
            } else {
                turnstileClosing = true;
                if (pb != null) {
                    MetroTurnstile.animateBarButtonsOut(pb, null);
                }
                java.util.List<View> targets = new java.util.ArrayList<View>();
                collectTurnstileTargets(swipeRootView, targets);
                // When returning to MainActivity via continuum arc, keep the header title steady
                // so it doesn't play turnstile-exit AND then reappear for the arc animation.
                if (getIntent() != null && getIntent().getBooleanExtra("from_continuum", false) && targets.size() > 1) {
                    targets.remove(0);
                }
                if (targets.isEmpty()) targets.add(swipeRootView);
                MetroTurnstile.playExit(targets, () -> {
                    ThemeManager.pendingResumeTurnstile = true;
                    ensureMainBehindIfTaskRoot();
                    SwipeBackActivity.super.finish();
                    overridePendingTransition(0, 0);
                });
                return;
            }
        }
        ensureMainBehindIfTaskRoot();
        super.finish();
        overridePendingTransition(0, 0);
    }

    private void ensureMainBehindIfTaskRoot() {
        Object self = this;
        if (getParent() == null && isTaskRoot() && !(self instanceof com.metrogram.app.MainActivity)
                && !(self instanceof com.metrogram.app.SplashActivity)
                && !(self instanceof com.metrogram.app.AuthActivity)
                && !(self instanceof com.metrogram.app.WelcomeLangActivity)) {
            try {
                android.content.Intent mIt = new android.content.Intent(this, com.metrogram.app.MainActivity.class);
                mIt.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(mIt);
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) {
            if (!backdropPopped) {
                backdropPopped = true;
                ThemeManager.removeBackdrop(myBackdrop);
            }
            if (swipeClearIv != null) swipeClearIv.setImageDrawable(null);
            if (swipeBackdropIv != null) swipeBackdropIv.setImageDrawable(null);
        }
        super.onDestroy();
    }
}
