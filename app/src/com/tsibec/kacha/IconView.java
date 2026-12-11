package com.tsibec.kacha;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** 线条图标，在 24×24 的格子里画。 */
final class IconView extends View {
    static final int HISTORY = 0, SETTINGS = 1, CLOSE = 2, BOOK = 3, BACK = 4, SEARCH = 5, MORE = 6,
            COPY = 7, READ = 8, PEN = 9;

    private final int kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private final RectF r = new RectF();

    IconView(Context c, int kind, String label) {
        super(c);
        this.kind = kind;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(label);
        setClickable(true);
    }

    void setColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float u = Math.min(getWidth(), getHeight()) / 24f * 0.92f;
        if (kind != HISTORY && kind != SETTINGS) u *= 0.92f;
        c.save();
        c.translate(getWidth() / 2f - 12 * u, getHeight() / 2f - 12 * u);
        c.scale(u, u);
        paint.setStrokeWidth(2);
        paint.setStyle(Paint.Style.STROKE);
        p.reset();
        switch (kind) {
            case HISTORY:
                r.set(3.5f, 3.5f, 20.5f, 20.5f);
                p.addArc(r, -200, 290);
                c.drawPath(p, paint);
                p.reset();
                p.moveTo(12, 8); p.lineTo(12, 12); p.lineTo(15, 14);
                p.moveTo(3.2f, 4.5f); p.lineTo(3.6f, 9.2f); p.lineTo(8.2f, 8.6f);
                break;
            case SETTINGS: {
                float[] xs = {6, 12, 18}, ys = {8, 15, 10};
                for (int i = 0; i < 3; i++) {
                    c.drawLine(xs[i], 4, xs[i], ys[i] - 2.2f, paint);
                    c.drawLine(xs[i], ys[i] + 2.2f, xs[i], 20, paint);
                    c.drawCircle(xs[i], ys[i], 2.2f, paint);
                }
                break;
            }
            case BOOK:
                // 摊开的本子：左右两页往中缝弯，中间一条书脊（原来的方框加横线看着像平板）
                p.moveTo(12, 7); p.quadTo(8, 4.5f, 3, 5); p.lineTo(3, 18); p.quadTo(8, 17.5f, 12, 20);
                p.quadTo(16, 17.5f, 21, 18); p.lineTo(21, 5); p.quadTo(16, 4.5f, 12, 7); p.lineTo(12, 20);
                break;
            case BACK:
                p.moveTo(15, 5); p.lineTo(8, 12); p.lineTo(15, 19);
                break;
            case SEARCH:
                c.drawCircle(11, 11, 6, paint);
                p.moveTo(20, 20); p.lineTo(15.5f, 15.5f);
                break;
            case MORE:
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 5.5f, 1.6f, paint);
                c.drawCircle(12, 12, 1.6f, paint);
                c.drawCircle(12, 18.5f, 1.6f, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case COPY:
                r.set(8, 8, 19, 20);
                c.drawRoundRect(r, 2, 2, paint);
                p.moveTo(5, 15); p.lineTo(5, 6); p.quadTo(5, 4, 7, 4); p.lineTo(15, 4);
                break;
            case READ:
                p.moveTo(4, 6); p.cubicTo(7, 4.5f, 9.5f, 4.5f, 12, 6); p.lineTo(12, 19); p.cubicTo(9.5f, 17.5f, 7, 17.5f, 4, 19); p.close();
                p.moveTo(20, 6); p.cubicTo(17, 4.5f, 14.5f, 4.5f, 12, 6); p.lineTo(12, 19); p.cubicTo(14.5f, 17.5f, 17, 17.5f, 20, 19); p.close();
                break;
            case PEN:
                p.moveTo(4, 20); p.lineTo(8, 20); p.lineTo(19, 9); p.lineTo(15, 5); p.lineTo(4, 16); p.close();
                break;
            default:
                c.drawLine(6, 6, 18, 18, paint);
                c.drawLine(18, 6, 6, 18, paint);
        }
        c.drawPath(p, paint);
        c.restore();
    }
}
