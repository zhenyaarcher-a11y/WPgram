package com.metrogram.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.widget.LinearLayout;
import com.metrogram.app.util.ThemeManager;

public class MetroBubbleLayout extends LinearLayout {
    public enum TailMode { NONE, OUT_BOTTOM_RIGHT, IN_TOP_LEFT }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private TailMode tailMode = TailMode.NONE;
    private int bgColor;
    private int maxWidth = 0;

    public MetroBubbleLayout(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setMaximumWidth(int maxWidth) {
        this.maxWidth = maxWidth;
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (maxWidth > 0) {
            int mode = MeasureSpec.getMode(widthMeasureSpec);
            int size = MeasureSpec.getSize(widthMeasureSpec);
            if (mode == MeasureSpec.UNSPECIFIED || size > maxWidth) {
                widthMeasureSpec = MeasureSpec.makeMeasureSpec(maxWidth, mode == MeasureSpec.EXACTLY ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST);
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    public void setBubbleStyle(int color, TailMode mode) {
        this.bgColor = color;
        this.tailMode = mode;
        paint.setColor(color);
        int pH = ThemeManager.dp(getContext(), 10);
        int pV = ThemeManager.dp(getContext(), 7);
        int tail = ThemeManager.dp(getContext(), 7);
        if (mode == TailMode.OUT_BOTTOM_RIGHT) {
            setPadding(pH, pV, pH, pV + tail);
        } else if (mode == TailMode.IN_TOP_LEFT) {
            setPadding(pH + tail, pV, pH, pV);
        } else {
            setPadding(pH, pV, pH, pV);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        int tail = ThemeManager.dp(getContext(), 7);
        paint.setColor(bgColor);

        if (tailMode == TailMode.OUT_BOTTOM_RIGHT) {
            canvas.drawRect(0, 0, w, h - tail, paint);
            Path p = new Path();
            float rightX = w - ThemeManager.dp(getContext(), 12);
            p.moveTo(rightX - tail, h - tail);
            p.lineTo(rightX, h - tail);
            p.lineTo(rightX, h);
            p.close();
            canvas.drawPath(p, paint);
        } else if (tailMode == TailMode.IN_TOP_LEFT) {
            canvas.drawRect(tail, 0, w, h, paint);
            Path p = new Path();
            float topY = ThemeManager.dp(getContext(), 8);
            p.moveTo(tail, topY);
            p.lineTo(0, topY + ThemeManager.dp(getContext(), 5));
            p.lineTo(tail, topY + ThemeManager.dp(getContext(), 10));
            p.close();
            canvas.drawPath(p, paint);
        } else {
            canvas.drawRect(0, 0, w, h, paint);
        }
        super.onDraw(canvas);
    }
}
