package com.metrogram.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import com.metrogram.app.util.ThemeManager;

public class MetroGlyphView extends View {
    public enum Glyph {
        CLOCK, CHECK, CLOSE, MENU, BOT_KB, BACKSPACE, NOTE, FLAME, PLUS, CHEVRON_DOWN, CHEVRON_RIGHT
    }

    private final Glyph glyph;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MetroGlyphView(Context ctx, Glyph glyph, int color, float strokeDp) {
        super(ctx);
        this.glyph = glyph;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(ThemeManager.dp(ctx, strokeDp));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        fillP.setColor(color);
        fillP.setStyle(Paint.Style.FILL);
    }

    public void setGlyphColor(int color) {
        p.setColor(color);
        fillP.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f, cy = h / 2f;
        float d = Math.min(w, h) * 0.36f;

        switch (glyph) {
            case CLOCK: {
                c.drawCircle(cx, cy, d, p);
                c.drawLine(cx, cy, cx, cy - d * 0.58f, p);
                c.drawLine(cx, cy, cx + d * 0.48f, cy + d * 0.12f, p);
                break;
            }
            case CHECK: {
                Path path = new Path();
                path.moveTo(cx - d * 0.72f, cy + d * 0.05f);
                path.lineTo(cx - d * 0.18f, cy + d * 0.62f);
                path.lineTo(cx + d * 0.78f, cy - d * 0.56f);
                c.drawPath(path, p);
                break;
            }
            case CLOSE: {
                c.drawLine(cx - d * 0.62f, cy - d * 0.62f, cx + d * 0.62f, cy + d * 0.62f, p);
                c.drawLine(cx + d * 0.62f, cy - d * 0.62f, cx - d * 0.62f, cy + d * 0.62f, p);
                break;
            }
            case MENU: {
                c.drawLine(cx - d * 0.75f, cy - d * 0.52f, cx + d * 0.75f, cy - d * 0.52f, p);
                c.drawLine(cx - d * 0.75f, cy, cx + d * 0.75f, cy, p);
                c.drawLine(cx - d * 0.75f, cy + d * 0.52f, cx + d * 0.75f, cy + d * 0.52f, p);
                break;
            }
            case BOT_KB: {
                float gap = d * 0.16f;
                float sq = d * 0.68f;
                c.drawRect(cx - gap - sq, cy - gap - sq, cx - gap, cy - gap, p);
                c.drawRect(cx + gap, cy - gap - sq, cx + gap + sq, cy - gap, p);
                c.drawRect(cx - gap - sq, cy + gap, cx - gap, cy + gap + sq, p);
                c.drawRect(cx + gap, cy + gap, cx + gap + sq, cy + gap + sq, p);
                break;
            }
            case BACKSPACE: {
                Path box = new Path();
                box.moveTo(cx - d * 0.88f, cy);
                box.lineTo(cx - d * 0.34f, cy - d * 0.58f);
                box.lineTo(cx + d * 0.85f, cy - d * 0.58f);
                box.lineTo(cx + d * 0.85f, cy + d * 0.58f);
                box.lineTo(cx - d * 0.34f, cy + d * 0.58f);
                box.close();
                c.drawPath(box, p);
                c.drawLine(cx + d * 0.02f, cy - d * 0.25f, cx + d * 0.48f, cy + d * 0.25f, p);
                c.drawLine(cx + d * 0.48f, cy - d * 0.25f, cx + d * 0.02f, cy + d * 0.25f, p);
                break;
            }
            case NOTE: {
                c.drawCircle(cx - d * 0.28f, cy + d * 0.42f, d * 0.26f, fillP);
                c.drawLine(cx - d * 0.04f, cy + d * 0.42f, cx - d * 0.04f, cy - d * 0.68f, p);
                c.drawLine(cx - d * 0.04f, cy - d * 0.68f, cx + d * 0.52f, cy - d * 0.42f, p);
                break;
            }
            case FLAME: {
                Path fl = new Path();
                fl.moveTo(cx, cy - d * 0.92f);
                fl.cubicTo(cx + d * 0.58f, cy - d * 0.35f, cx + d * 0.72f, cy + d * 0.35f, cx, cy + d * 0.88f);
                fl.cubicTo(cx - d * 0.72f, cy + d * 0.35f, cx - d * 0.58f, cy - d * 0.35f, cx, cy - d * 0.92f);
                fl.close();
                c.drawPath(fl, fillP);
                break;
            }
            case PLUS: {
                c.drawLine(cx - d * 0.65f, cy, cx + d * 0.65f, cy, p);
                c.drawLine(cx, cy - d * 0.65f, cx, cy + d * 0.65f, p);
                break;
            }
            case CHEVRON_DOWN: {
                Path cd = new Path();
                cd.moveTo(cx - d * 0.58f, cy - d * 0.25f);
                cd.lineTo(cx, cy + d * 0.35f);
                cd.lineTo(cx + d * 0.58f, cy - d * 0.25f);
                c.drawPath(cd, p);
                break;
            }
            case CHEVRON_RIGHT: {
                Path cr = new Path();
                cr.moveTo(cx - d * 0.25f, cy - d * 0.58f);
                cr.lineTo(cx + d * 0.35f, cy);
                cr.lineTo(cx - d * 0.25f, cy + d * 0.58f);
                c.drawPath(cr, p);
                break;
            }
        }
    }
}
