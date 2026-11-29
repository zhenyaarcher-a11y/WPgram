package com.metrogram.app.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Scroller;

public class MetroPivotView extends ViewGroup {
    public interface OnPageChangeListener {
        void onPageScrolled(float positionOffset);
        void onPageSelected(int position);
    }

    private final Scroller scroller;
    private VelocityTracker velocityTracker;
    private int currentPage = 0;
    private float lastX, lastY;
    private boolean isDragging = false;
    private final int touchSlop;
    private OnPageChangeListener listener;

    public MetroPivotView(Context context) {
        super(context);
        scroller = new Scroller(context, new DecelerateInterpolator(2.2f));
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public void setOnPageChangeListener(OnPageChangeListener l) {
        this.listener = l;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(w, h);
        int cw = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(cw, ch);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).layout(i * w, 0, (i + 1) * w, h);
        }
        scrollTo(currentPage * w, 0);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE && isDragging) return true;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                lastX = ev.getX();
                lastY = ev.getY();
                if (!scroller.isFinished()) {
                    scroller.abortAnimation();
                }
                isDragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(ev.getX() - lastX);
                float dy = Math.abs(ev.getY() - lastY);
                if (dx > touchSlop && dx > dy * 1.25f) {
                    isDragging = true;
                    lastX = ev.getX();
                    return true;
                }
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);
        int w = getWidth();
        if (w <= 0) return true;

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = ev.getX();
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = lastX - ev.getX();
                lastX = ev.getX();
                int newX = getScrollX() + Math.round(dx);
                int maxScroll = Math.max(0, (getChildCount() - 1) * w);
                if (newX < 0) newX = 0;
                if (newX > maxScroll) newX = maxScroll;
                scrollTo(newX, 0);
                if (listener != null) listener.onPageScrolled((float) newX / w);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                velocityTracker.computeCurrentVelocity(1000);
                float vx = velocityTracker.getXVelocity();
                velocityTracker.recycle();
                velocityTracker = null;
                int target = currentPage;
                if (vx < -450 && currentPage < getChildCount() - 1) {
                    target = currentPage + 1;
                } else if (vx > 450 && currentPage > 0) {
                    target = currentPage - 1;
                } else {
                    target = Math.round((float) getScrollX() / w);
                }
                setCurrentPage(target, true);
                break;
        }
        return true;
    }

    public void setCurrentPage(int page, boolean animate) {
        if (getChildCount() == 0) return;
        page = Math.max(0, Math.min(getChildCount() - 1, page));
        currentPage = page;
        int w = getWidth();
        int destX = page * w;
        if (animate && w > 0) {
            int dx = destX - getScrollX();
            scroller.startScroll(getScrollX(), 0, dx, 0, 260);
            invalidate();
        } else {
            scrollTo(destX, 0);
            if (listener != null) listener.onPageScrolled((float) page);
        }
        if (listener != null) listener.onPageSelected(page);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            int w = getWidth();
            if (listener != null && w > 0) listener.onPageScrolled((float) scroller.getCurrX() / w);
            if (android.os.Build.VERSION.SDK_INT >= 16) postInvalidateOnAnimation(); else postInvalidate();
        }
    }
}
