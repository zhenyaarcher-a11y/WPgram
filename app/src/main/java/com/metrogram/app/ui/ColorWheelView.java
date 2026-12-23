package com.metrogram.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.MotionEvent;
import android.view.View;

public class ColorWheelView extends View {
    public interface OnColorChangedListener {
        void onColorChanged(int color);
    }

    private final Paint wheelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectorOuterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectorInnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] hsv = new float[]{0f, 1f, 1f};
    private float cx, cy, radius;
    private OnColorChangedListener listener;
    private int lastBuiltRadius = -1;

    public ColorWheelView(Context context) {
        super(context);
        // Needed on older Android for ComposeShader with two Gradients
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2f);
        borderPaint.setColor(0x44888888);

        selectorOuterPaint.setStyle(Paint.Style.STROKE);
        selectorOuterPaint.setStrokeWidth(5f);
        selectorOuterPaint.setColor(0xFFFFFFFF);

        selectorInnerPaint.setStyle(Paint.Style.FILL);
    }

    public void setOnColorChangedListener(OnColorChangedListener l) {
        this.listener = l;
    }

    public int getColor() {
        return Color.HSVToColor(hsv);
    }

    public float getBrightness() {
        return hsv[2];
    }

    public void setBrightness(float v) {
        hsv[2] = Math.max(0f, Math.min(1f, v));
        if (lastBuiltRadius > 0) rebuildShader();
        invalidate();
        if (listener != null) listener.onColorChanged(getColor());
    }

    public void setColor(int color) {
        Color.colorToHSV(color, hsv);
        if (lastBuiltRadius > 0) rebuildShader();
        invalidate();
    }

    private void rebuildShader() {
        int[] colors = new int[]{
            Color.RED, Color.MAGENTA, Color.BLUE, Color.CYAN,
            Color.GREEN, Color.YELLOW, Color.RED
        };
        Shader hue = new SweepGradient(cx, cy, colors, null);
        Shader sat = new RadialGradient(cx, cy, Math.max(1f, radius), 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP);
        ComposeShader combined = new ComposeShader(hue, sat, PorterDuff.Mode.SRC_OVER);
        wheelPaint.setShader(combined);
        lastBuiltRadius = Math.round(radius);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w / 2f;
        cy = h / 2f;
        radius = Math.min(w, h) / 2f - 10f;
        if (radius > 0) rebuildShader();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (radius <= 0) return;
        int curColor = getColor();
        canvas.drawCircle(cx, cy, radius, wheelPaint);
        if (hsv[2] < 0.999f) {
            Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            dimPaint.setColor(Color.argb(Math.round((1f - hsv[2]) * 255f), 0, 0, 0));
            canvas.drawCircle(cx, cy, radius, dimPaint);
        }
        canvas.drawCircle(cx, cy, radius, borderPaint);

        double angleRad = Math.toRadians(-hsv[0]);
        float r = hsv[1] * radius;
        float sx = cx + (float) (Math.cos(angleRad) * r);
        float sy = cy + (float) (Math.sin(angleRad) * r);
        selectorInnerPaint.setColor(curColor);
        canvas.drawCircle(sx, sy, 14f, selectorInnerPaint);
        canvas.drawCircle(sx, sy, 14f, selectorOuterPaint);
        canvas.drawCircle(sx, sy, 16f, borderPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float dx = event.getX() - cx;
            float dy = event.getY() - cy;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            float angle = (float) Math.toDegrees(Math.atan2(-dy, dx));
            if (angle < 0) angle += 360f;
            hsv[0] = angle;
            hsv[1] = Math.min(1f, dist / Math.max(1f, radius));
            invalidate();
            if (listener != null) listener.onColorChanged(getColor());
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }
        return super.onTouchEvent(event);
    }
}
