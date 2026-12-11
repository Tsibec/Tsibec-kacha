package com.tsibec.kacha;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** 本子页的一个文件夹：一颗小果冻。最近三天打开过的醒着，其余在睡觉；按下去会压扁。 */
final class BlobView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path(), edge = new Path(), p = new Path();
    private final RectF r = new RectF();
    private int color, dark;
    private boolean awake, dashed;
    private int dashColor;

    BlobView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(Palette.FACE);
        setClickable(true);
    }

    void set(int color, int dark, boolean awake) {
        this.color = color;
        this.dark = dark;
        this.awake = awake;
        dashed = false;
        invalidate();
    }

    /** 「新文件夹」那格：虚线框加一个加号。 */
    void setDashed(int c) {
        dashed = true;
        dashColor = c;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float e = h * 0.08f;
        float[] radii = {h * 0.42f, h * 0.42f, h * 0.44f, h * 0.44f, h * 0.30f, h * 0.30f, h * 0.32f, h * 0.32f};
        body.reset();
        r.set(0, 0, w, h - e);
        body.addRoundRect(r, radii, Path.Direction.CW);
        edge.reset();
        r.set(0, e, w, h);
        edge.addRoundRect(r, radii, Path.Direction.CW);
        setPivotX(w / 2f);
        setPivotY(h);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (dashed) {
            line.setColor(dashColor);
            line.setStrokeWidth(h * 0.025f);
            line.setPathEffect(new android.graphics.DashPathEffect(new float[]{h * 0.07f, h * 0.05f}, 0));
            r.set(2, 2, w - 2, h - h * 0.08f);
            c.drawRoundRect(r, h * 0.38f, h * 0.38f, line);
            line.setPathEffect(null);
            line.setStrokeWidth(h * 0.035f);
            float cx = w / 2f, cy = (h - h * 0.08f) / 2f, s = h * 0.14f;
            c.drawLine(cx - s, cy, cx + s, cy, line);
            c.drawLine(cx, cy - s, cx, cy + s, line);
            return;
        }
        fill.setColor(dark);
        c.drawPath(edge, fill);
        fill.setColor(color);
        c.drawPath(body, fill);
        fill.setColor(0x80FFFFFF);
        r.set(w * 0.13f, h * 0.12f, w * 0.34f, h * 0.24f);
        c.drawRoundRect(r, h * 0.06f, h * 0.06f, fill);

        float u = h / 76f;
        float cx = w / 2f, cy = (h - h * 0.08f) / 2f;
        line.setColor(Palette.FACE);
        line.setStrokeWidth(2.4f * u);
        fill.setColor(Palette.FACE);
        p.reset();
        if (awake) {
            c.drawCircle(cx - 9 * u, cy - 3 * u, 2.6f * u, fill);
            c.drawCircle(cx + 9 * u, cy - 3 * u, 2.6f * u, fill);
            p.moveTo(cx - 5 * u, cy + 3 * u);
            p.quadTo(cx, cy + 8 * u, cx + 5 * u, cy + 3 * u);
        } else {
            p.moveTo(cx - 12 * u, cy - 2 * u); p.lineTo(cx - 6 * u, cy - 2 * u);
            p.moveTo(cx + 6 * u, cy - 2 * u); p.lineTo(cx + 12 * u, cy - 2 * u);
            p.moveTo(cx - 3 * u, cy + 6 * u); p.lineTo(cx + 3 * u, cy + 6 * u);
        }
        c.drawPath(p, line);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) animate().scaleX(1.08f).scaleY(0.86f).setDuration(120).start();
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
            animate().scaleX(1).scaleY(1).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(3)).start();
        return super.onTouchEvent(e);
    }
}
