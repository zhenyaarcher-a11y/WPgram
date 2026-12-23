package com.metrogram.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import com.metrogram.app.R;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;

public class MetroCircleButton extends View {
    public enum IconType {
        SEARCH, SELECT, EDIT, BACK, ATTACH, EMOJI, SEND, ADD, MORE, DOWN, MENTIONS, CHAT, TO_START, SCROLL_BOTTOM, CLOSE, CLEAR, DELETE, MUTE, UNMUTE, PLAY, PAUSE, PREV, NEXT, MENU, MIC, VIDEO_NOTE, CAMERA, FLIP_CAM, PIN, MARK_READ, COPY, FORWARD, EXPAND, COLLAPSE, ARCHIVE
    }

    private IconType icon;
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int fgColor;
    private boolean pressed = false;
    private String badgeText = "";

    public void setIconType(IconType icon) {
        this.icon = icon;
        invalidate();
    }

    public MetroCircleButton(Context context, IconType icon) {
        super(context);
        this.icon = icon;
        refreshTheme();
        MetroTilt.attach(this);
    }

    public void setIcon(IconType icon) {
        this.icon = icon;
        invalidate();
    }

    public void setBadgeText(String txt) {
        this.badgeText = txt == null ? "" : txt;
        invalidate();
    }

    public void setFixedColor(int color) {
        fgColor = color;
        strokePaint.setColor(color);
        invalidate();
    }

    public void refreshTheme() {
        fgColor = ThemeManager.textColor(getContext());
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(ThemeManager.dp(getContext(), 1.9f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setColor(fgColor);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(ThemeManager.getAccentColor(getContext()));
        invalidate();
    }

    @Override
    public boolean performClick() {
        WpSoundHelper.playUiSelect(getContext());
        return super.performClick();
    }

    private int getPhosphorResId() {
        if (icon == null) return 0;
        switch (icon) {
            case SEARCH: return R.drawable.ic_ph_magnifying_glass;
            case BACK: return R.drawable.ic_ph_arrow_left;
            case EDIT: return R.drawable.ic_ph_pencil;
            case ADD: return R.drawable.ic_ph_plus;
            case CLOSE: return R.drawable.ic_ph_x;
            case DELETE: return R.drawable.ic_ph_trash;
            case COPY: return R.drawable.ic_ph_copy;
            case DOWN: return R.drawable.ic_ph_download;
            case TO_START: return R.drawable.ic_ph_arrow_up;
            case SCROLL_BOTTOM: return R.drawable.ic_ph_arrow_down;
            case PLAY: return R.drawable.ic_ph_play;
            case MORE: return R.drawable.ic_ph_dots_three;
            case MARK_READ: return R.drawable.ic_ph_check;
            default: return 0;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            pressed = true;
            invalidate();
        } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            pressed = false;
            invalidate();
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) / 2f - ThemeManager.dp(getContext(), 2f);

        if (pressed) {
            fillPaint.setColor(ThemeManager.getAccentColor(getContext()));
            c.drawCircle(cx, cy, r, fillPaint);
            strokePaint.setColor(0xFFFFFFFF);
        } else {
            strokePaint.setColor(fgColor);
        }
        if (icon != IconType.MORE) {
            c.drawCircle(cx, cy, r, strokePaint);
        }

        int phRes = getPhosphorResId();
        if (phRes != 0) {
            Drawable dr = getContext().getDrawable(phRes);
            if (dr != null) {
                dr = dr.mutate();
                int iconCol = (icon == IconType.MORE)
                    ? (pressed ? ThemeManager.getAccentColor(getContext()) : fgColor)
                    : (pressed ? 0xFFFFFFFF : fgColor);
                dr.setColorFilter(iconCol, PorterDuff.Mode.SRC_IN);
                float ir = r * (icon == IconType.MORE ? 0.64f : 0.56f);
                dr.setBounds(Math.round(cx - ir), Math.round(cy - ir), Math.round(cx + ir), Math.round(cy + ir));
                dr.draw(c);
                return;
            }
        }

        float d = r * 0.48f;
        switch (icon) {
            case SEARCH: {
                float cr = d * 0.56f;
                c.drawCircle(cx - d * 0.16f, cy - d * 0.16f, cr, strokePaint);
                c.drawLine(cx + cr * 0.45f, cy + cr * 0.45f, cx + d * 0.78f, cy + d * 0.78f, strokePaint);
                break;
            }
            case BACK: {
                c.drawLine(cx + d * 0.65f, cy, cx - d * 0.65f, cy, strokePaint);
                c.drawLine(cx - d * 0.1f, cy - d * 0.55f, cx - d * 0.65f, cy, strokePaint);
                c.drawLine(cx - d * 0.1f, cy + d * 0.55f, cx - d * 0.65f, cy, strokePaint);
                break;
            }
            case SEND: {
                Path p = new Path();
                p.moveTo(cx - d * 0.55f, cy - d * 0.52f);
                p.lineTo(cx + d * 0.72f, cy);
                p.lineTo(cx - d * 0.55f, cy + d * 0.52f);
                p.lineTo(cx - d * 0.25f, cy);
                p.close();
                c.drawPath(p, strokePaint);
                break;
            }
            case EDIT: {
                Path p = new Path();
                p.moveTo(cx - d * 0.65f, cy + d * 0.65f);
                p.lineTo(cx - d * 0.55f, cy + d * 0.25f);
                p.lineTo(cx + d * 0.35f, cy - d * 0.65f);
                p.lineTo(cx + d * 0.68f, cy - d * 0.32f);
                p.lineTo(cx - d * 0.22f, cy + d * 0.58f);
                p.close();
                c.drawPath(p, strokePaint);
                break;
            }
            case SELECT: {
                for (int i = -1; i <= 1; i++) {
                    float y = cy + i * d * 0.5f;
                    c.drawLine(cx - d * 0.68f, y, cx - d * 0.45f, y + d * 0.18f, strokePaint);
                    c.drawLine(cx - d * 0.45f, y + d * 0.18f, cx - d * 0.15f, y - d * 0.16f, strokePaint);
                    c.drawLine(cx + d * 0.08f, y, cx + d * 0.72f, y, strokePaint);
                }
                break;
            }
            case ATTACH: {
                float s = r * 0.58f;
                float x1 = cx - s * 0.54f;
                float x2 = cx - s * 0.18f;
                float x3 = cx + s * 0.18f;
                float x4 = cx + s * 0.54f;
                Path p = new Path();
                p.moveTo(x2, cy - s * 0.35f);
                p.lineTo(x2, cy + s * 0.38f);
                p.arcTo(new RectF(x2, cy + s * 0.20f, x3, cy + s * 0.56f), 180, -180, false);
                p.lineTo(x3, cy - s * 0.62f);
                p.arcTo(new RectF(x1, cy - s * 0.98f, x3, cy - s * 0.26f), 0, -180, false);
                p.lineTo(x1, cy + s * 0.44f);
                p.arcTo(new RectF(x1, cy - s * 0.10f, x4, cy + s * 0.98f), 180, -180, false);
                p.lineTo(x4, cy - s * 0.30f);
                c.drawPath(p, strokePaint);
                break;
            }
            case EMOJI: {
                float s = r * 0.58f;
                Paint dotP = new Paint(Paint.ANTI_ALIAS_FLAG);
                dotP.setStyle(Paint.Style.FILL);
                dotP.setColor(pressed ? 0xFFFFFFFF : fgColor);
                c.drawCircle(cx - s * 0.30f, cy - s * 0.24f, s * 0.135f, dotP);
                c.drawCircle(cx + s * 0.30f, cy - s * 0.24f, s * 0.135f, dotP);
                RectF oval = new RectF(cx - s * 0.50f, cy - s * 0.32f, cx + s * 0.50f, cy + s * 0.62f);
                c.drawArc(oval, 20, 140, false, strokePaint);
                break;
            }
            case ADD: {
                c.drawLine(cx - d * 0.6f, cy, cx + d * 0.6f, cy, strokePaint);
                c.drawLine(cx, cy - d * 0.6f, cx, cy + d * 0.6f, strokePaint);
                break;
            }
            case DOWN: {
                c.drawLine(cx, cy - d * 0.6f, cx, cy + d * 0.45f, strokePaint);
                c.drawLine(cx - d * 0.45f, cy + d * 0.02f, cx, cy + d * 0.45f, strokePaint);
                c.drawLine(cx + d * 0.45f, cy + d * 0.02f, cx, cy + d * 0.45f, strokePaint);
                c.drawLine(cx - d * 0.55f, cy + d * 0.7f, cx + d * 0.55f, cy + d * 0.7f, strokePaint);
                break;
            }
            case TO_START: {
                c.drawLine(cx - d * 0.55f, cy - d * 0.6f, cx + d * 0.55f, cy - d * 0.6f, strokePaint);
                c.drawLine(cx, cy - d * 0.25f, cx, cy + d * 0.65f, strokePaint);
                c.drawLine(cx - d * 0.42f, cy + d * 0.18f, cx, cy - d * 0.25f, strokePaint);
                c.drawLine(cx + d * 0.42f, cy + d * 0.18f, cx, cy - d * 0.25f, strokePaint);
                break;
            }
            case CLOSE: {
                c.drawLine(cx - d * 0.48f, cy - d * 0.48f, cx + d * 0.48f, cy + d * 0.48f, strokePaint);
                c.drawLine(cx + d * 0.48f, cy - d * 0.48f, cx - d * 0.48f, cy + d * 0.48f, strokePaint);
                break;
            }
            case CHAT: {
                Path p = new Path();
                p.moveTo(cx - d * 0.68f, cy - d * 0.52f);
                p.lineTo(cx + d * 0.68f, cy - d * 0.52f);
                p.lineTo(cx + d * 0.68f, cy + d * 0.35f);
                p.lineTo(cx - d * 0.12f, cy + d * 0.35f);
                p.lineTo(cx - d * 0.55f, cy + d * 0.68f);
                p.lineTo(cx - d * 0.42f, cy + d * 0.35f);
                p.lineTo(cx - d * 0.68f, cy + d * 0.35f);
                p.close();
                c.drawPath(p, strokePaint);
                break;
            }
            case CLEAR: {
                c.drawLine(cx - d * 0.6f, cy - d * 0.42f, cx + d * 0.6f, cy - d * 0.42f, strokePaint);
                c.drawLine(cx - d * 0.38f, cy, cx + d * 0.6f, cy, strokePaint);
                c.drawLine(cx - d * 0.16f, cy + d * 0.42f, cx + d * 0.6f, cy + d * 0.42f, strokePaint);
                break;
            }
            case DELETE: {
                c.drawLine(cx - d * 0.22f, cy - d * 0.65f, cx + d * 0.22f, cy - d * 0.65f, strokePaint);
                c.drawLine(cx - d * 0.6f, cy - d * 0.45f, cx + d * 0.6f, cy - d * 0.45f, strokePaint);
                c.drawRect(cx - d * 0.42f, cy - d * 0.45f, cx + d * 0.42f, cy + d * 0.62f, strokePaint);
                c.drawLine(cx - d * 0.15f, cy - d * 0.15f, cx - d * 0.15f, cy + d * 0.35f, strokePaint);
                c.drawLine(cx + d * 0.15f, cy - d * 0.15f, cx + d * 0.15f, cy + d * 0.35f, strokePaint);
                break;
            }
            case MUTE: {
                Path sp = new Path();
                sp.moveTo(cx - d * 0.55f, cy - d * 0.22f);
                sp.lineTo(cx - d * 0.2f, cy - d * 0.22f);
                sp.lineTo(cx + d * 0.25f, cy - d * 0.55f);
                sp.lineTo(cx + d * 0.25f, cy + d * 0.55f);
                sp.lineTo(cx - d * 0.2f, cy + d * 0.22f);
                sp.lineTo(cx - d * 0.55f, cy + d * 0.22f);
                sp.close();
                c.drawPath(sp, strokePaint);
                c.drawLine(cx - d * 0.62f, cy - d * 0.62f, cx + d * 0.62f, cy + d * 0.62f, strokePaint);
                break;
            }
            case UNMUTE: {
                Path sp = new Path();
                sp.moveTo(cx - d * 0.65f, cy - d * 0.22f);
                sp.lineTo(cx - d * 0.30f, cy - d * 0.22f);
                sp.lineTo(cx + d * 0.12f, cy - d * 0.55f);
                sp.lineTo(cx + d * 0.12f, cy + d * 0.55f);
                sp.lineTo(cx - d * 0.30f, cy + d * 0.22f);
                sp.lineTo(cx - d * 0.65f, cy + d * 0.22f);
                sp.close();
                c.drawPath(sp, strokePaint);
                RectF r1 = new RectF(cx + d * 0.05f, cy - d * 0.28f, cx + d * 0.42f, cy + d * 0.28f);
                c.drawArc(r1, -55, 110, false, strokePaint);
                RectF r2 = new RectF(cx + d * 0.14f, cy - d * 0.50f, cx + d * 0.68f, cy + d * 0.50f);
                c.drawArc(r2, -55, 110, false, strokePaint);
                break;
            }
            case MENTIONS: {
                Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
                tp.setColor(pressed ? 0xFFFFFFFF : fgColor);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTextSize(r * 0.95f);
                c.drawText("@", cx, cy + r * 0.32f, tp);
                if (!badgeText.isEmpty()) {
                    fillPaint.setColor(ThemeManager.getAccentColor(getContext()));
                    c.drawRect(w - ThemeManager.dp(getContext(), 14), 0, w, ThemeManager.dp(getContext(), 14), fillPaint);
                    Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    bp.setColor(0xFFFFFFFF);
                    bp.setTextAlign(Paint.Align.CENTER);
                    bp.setTextSize(ThemeManager.dp(getContext(), 9.5f));
                    c.drawText(badgeText, w - ThemeManager.dp(getContext(), 7), ThemeManager.dp(getContext(), 10.5f), bp);
                }
                break;
            }
            case MORE: {
                Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
                dp.setColor(pressed ? ThemeManager.getAccentColor(getContext()) : fgColor);
                float dr = ThemeManager.dp(getContext(), 1.8f);
                c.drawCircle(cx - dr * 3.5f, cy, dr, dp);
                c.drawCircle(cx, cy, dr, dp);
                c.drawCircle(cx + dr * 3.5f, cy, dr, dp);
                break;
            }
            case PLAY: {
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setStyle(Paint.Style.FILL);
                fp.setColor(pressed ? 0xFFFFFFFF : fgColor);
                Path p = new Path();
                p.moveTo(cx - d * 0.36f, cy - d * 0.6f);
                p.lineTo(cx + d * 0.65f, cy);
                p.lineTo(cx - d * 0.36f, cy + d * 0.6f);
                p.close();
                c.drawPath(p, fp);
                break;
            }
            case PAUSE: {
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setStyle(Paint.Style.FILL);
                fp.setColor(pressed ? 0xFFFFFFFF : fgColor);
                float bw = Math.max(2.5f, d * 0.32f);
                c.drawRect(cx - d * 0.46f, cy - d * 0.56f, cx - d * 0.46f + bw, cy + d * 0.56f, fp);
                c.drawRect(cx + d * 0.46f - bw, cy - d * 0.56f, cx + d * 0.46f, cy + d * 0.56f, fp);
                break;
            }
            case PREV: {
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setStyle(Paint.Style.FILL);
                fp.setColor(pressed ? 0xFFFFFFFF : fgColor);
                float bw = Math.max(2f, d * 0.22f);
                c.drawRect(cx - d * 0.56f, cy - d * 0.5f, cx - d * 0.56f + bw, cy + d * 0.5f, fp);
                Path p = new Path();
                p.moveTo(cx + d * 0.52f, cy - d * 0.5f);
                p.lineTo(cx - d * 0.26f, cy);
                p.lineTo(cx + d * 0.52f, cy + d * 0.5f);
                p.close();
                c.drawPath(p, fp);
                break;
            }
            case NEXT: {
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setStyle(Paint.Style.FILL);
                fp.setColor(pressed ? 0xFFFFFFFF : fgColor);
                float bw = Math.max(2f, d * 0.22f);
                c.drawRect(cx + d * 0.56f - bw, cy - d * 0.5f, cx + d * 0.56f, cy + d * 0.5f, fp);
                Path p = new Path();
                p.moveTo(cx - d * 0.52f, cy - d * 0.5f);
                p.lineTo(cx + d * 0.26f, cy);
                p.lineTo(cx - d * 0.52f, cy + d * 0.5f);
                p.close();
                c.drawPath(p, fp);
                break;
            }
            case MENU: {
                c.drawLine(cx - d * 0.56f, cy - d * 0.42f, cx + d * 0.56f, cy - d * 0.42f, strokePaint);
                c.drawLine(cx - d * 0.56f, cy, cx + d * 0.56f, cy, strokePaint);
                c.drawLine(cx - d * 0.56f, cy + d * 0.42f, cx + d * 0.56f, cy + d * 0.42f, strokePaint);
                break;
            }
            case MIC: {
                float s = r * 0.58f;
                float mw = s * 0.24f;
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setStyle(Paint.Style.FILL);
                fp.setColor(pressed ? 0xFFFFFFFF : fgColor);
                RectF micBody = new RectF(cx - mw, cy - s * 0.88f, cx + mw, cy + s * 0.16f);
                c.drawRoundRect(micBody, mw, mw, fp);
                float uw = s * 0.48f;
                RectF arc = new RectF(cx - uw, cy - s * 0.34f, cx + uw, cy + s * 0.44f);
                c.drawArc(arc, 0, 180, false, strokePaint);
                c.drawLine(cx, cy + s * 0.44f, cx, cy + s * 0.80f, strokePaint);
                c.drawLine(cx - s * 0.34f, cy + s * 0.80f, cx + s * 0.34f, cy + s * 0.80f, strokePaint);
                break;
            }
            case VIDEO_NOTE: {
                float s = r * 0.58f;
                RectF body = new RectF(cx - s * 0.72f, cy - s * 0.42f, cx + s * 0.18f, cy + s * 0.42f);
                c.drawRoundRect(body, s * 0.12f, s * 0.12f, strokePaint);
                Path lens = new Path();
                lens.moveTo(cx + s * 0.18f, cy - s * 0.16f);
                lens.lineTo(cx + s * 0.72f, cy - s * 0.40f);
                lens.lineTo(cx + s * 0.72f, cy + s * 0.40f);
                lens.lineTo(cx + s * 0.18f, cy + s * 0.16f);
                lens.close();
                c.drawPath(lens, strokePaint);
                break;
            }
            case CAMERA: {
                float bw = d * 0.68f;
                float bh = d * 0.44f;
                c.drawRect(cx - bw, cy - bh + d * 0.08f, cx + bw, cy + bh + d * 0.08f, strokePaint);
                Path top = new Path();
                top.moveTo(cx - bw * 0.45f, cy - bh + d * 0.08f);
                top.lineTo(cx - bw * 0.25f, cy - bh - d * 0.18f);
                top.lineTo(cx + bw * 0.25f, cy - bh - d * 0.18f);
                top.lineTo(cx + bw * 0.45f, cy - bh + d * 0.08f);
                c.drawPath(top, strokePaint);
                c.drawCircle(cx, cy + d * 0.08f, d * 0.24f, strokePaint);
                break;
            }
            case FLIP_CAM: {
                float ar = d * 0.54f;
                RectF oval = new RectF(cx - ar, cy - ar, cx + ar, cy + ar);
                c.drawArc(oval, -150, 125, false, strokePaint);
                c.drawArc(oval, 30, 125, false, strokePaint);
                // Arrowheads
                c.drawLine(cx + ar * 0.88f, cy - ar * 0.38f, cx + ar * 0.88f, cy - ar * 0.02f, strokePaint);
                c.drawLine(cx + ar * 0.88f, cy - ar * 0.38f, cx + ar * 0.52f, cy - ar * 0.38f, strokePaint);
                c.drawLine(cx - ar * 0.88f, cy + ar * 0.38f, cx - ar * 0.88f, cy + ar * 0.02f, strokePaint);
                c.drawLine(cx - ar * 0.88f, cy + ar * 0.38f, cx - ar * 0.52f, cy + ar * 0.38f, strokePaint);
                break;
            }
            case PIN: {
                // Tilted pushpin icon
                c.save();
                c.rotate(45f, cx, cy);
                c.drawLine(cx - d * 0.34f, cy - d * 0.55f, cx + d * 0.34f, cy - d * 0.55f, strokePaint);
                c.drawLine(cx - d * 0.24f, cy - d * 0.55f, cx - d * 0.28f, cy - d * 0.05f, strokePaint);
                c.drawLine(cx + d * 0.24f, cy - d * 0.55f, cx + d * 0.28f, cy - d * 0.05f, strokePaint);
                c.drawLine(cx - d * 0.48f, cy - d * 0.05f, cx + d * 0.48f, cy - d * 0.05f, strokePaint);
                c.drawLine(cx, cy - d * 0.05f, cx, cy + d * 0.65f, strokePaint);
                c.restore();
                break;
            }
            case MARK_READ: {
                // Double checkmark
                c.drawLine(cx - d * 0.68f, cy + d * 0.05f, cx - d * 0.34f, cy + d * 0.40f, strokePaint);
                c.drawLine(cx - d * 0.34f, cy + d * 0.40f, cx + d * 0.22f, cy - d * 0.36f, strokePaint);
                c.drawLine(cx - d * 0.04f, cy + d * 0.24f, cx + d * 0.12f, cy + d * 0.40f, strokePaint);
                c.drawLine(cx + d * 0.12f, cy + d * 0.40f, cx + d * 0.68f, cy - d * 0.36f, strokePaint);
                break;
            }
            case COPY: {
                c.drawRect(cx - d * 0.48f, cy - d * 0.25f, cx + d * 0.22f, cy + d * 0.58f, strokePaint);
                Path p2 = new Path();
                p2.moveTo(cx - d * 0.18f, cy - d * 0.25f);
                p2.lineTo(cx - d * 0.18f, cy - d * 0.55f);
                p2.lineTo(cx + d * 0.50f, cy - d * 0.55f);
                p2.lineTo(cx + d * 0.50f, cy + d * 0.28f);
                p2.lineTo(cx + d * 0.22f, cy + d * 0.28f);
                c.drawPath(p2, strokePaint);
                break;
            }
            case FORWARD: {
                Path p2 = new Path();
                p2.moveTo(cx - d * 0.62f, cy + d * 0.48f);
                p2.quadTo(cx - d * 0.55f, cy - d * 0.12f, cx + d * 0.55f, cy - d * 0.12f);
                c.drawPath(p2, strokePaint);
                c.drawLine(cx + d * 0.14f, cy - d * 0.50f, cx + d * 0.58f, cy - d * 0.12f, strokePaint);
                c.drawLine(cx + d * 0.14f, cy + d * 0.26f, cx + d * 0.58f, cy - d * 0.12f, strokePaint);
                break;
            }
            case EXPAND: {
                float k = d * 0.55f;
                c.drawLine(cx + k * 0.2f, cy - k * 0.2f, cx + k, cy - k, strokePaint);
                c.drawLine(cx + k * 0.45f, cy - k, cx + k, cy - k, strokePaint);
                c.drawLine(cx + k, cy - k * 0.45f, cx + k, cy - k, strokePaint);
                c.drawLine(cx - k * 0.2f, cy + k * 0.2f, cx - k, cy + k, strokePaint);
                c.drawLine(cx - k * 0.45f, cy + k, cx - k, cy + k, strokePaint);
                c.drawLine(cx - k, cy + k * 0.45f, cx - k, cy + k, strokePaint);
                break;
            }
            case ARCHIVE: {
                // Metro archive box: top lid + body + horizontal slot
                c.drawRect(cx - d * 0.64f, cy - d * 0.56f, cx + d * 0.64f, cy - d * 0.24f, strokePaint);
                c.drawRect(cx - d * 0.52f, cy - d * 0.24f, cx + d * 0.52f, cy + d * 0.56f, strokePaint);
                c.drawLine(cx - d * 0.22f, cy + d * 0.08f, cx + d * 0.22f, cy + d * 0.08f, strokePaint);
                break;
            }
            case COLLAPSE: {
                float k = d * 0.55f;
                c.drawLine(cx + k, cy - k, cx + k * 0.2f, cy - k * 0.2f, strokePaint);
                c.drawLine(cx + k * 0.2f, cy - k * 0.72f, cx + k * 0.2f, cy - k * 0.2f, strokePaint);
                c.drawLine(cx + k * 0.72f, cy - k * 0.2f, cx + k * 0.2f, cy - k * 0.2f, strokePaint);
                c.drawLine(cx - k, cy + k, cx - k * 0.2f, cy + k * 0.2f, strokePaint);
                c.drawLine(cx - k * 0.2f, cy + k * 0.72f, cx - k * 0.2f, cy + k * 0.2f, strokePaint);
                c.drawLine(cx - k * 0.72f, cy + k * 0.2f, cx - k * 0.2f, cy + k * 0.2f, strokePaint);
                break;
            }
        }
    }
}
