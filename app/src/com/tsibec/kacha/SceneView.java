package com.tsibec.kacha;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * 顶部的「果冻小世界」：天空、三层山丘、口味道具、气泡，
 * 以及今晚攒下的星星（夜间）或糖豆（白天）。
 * 坐标沿用样图的 250×200 画布（天上的东西往下挪过，避开顶栏按钮）：横向拉伸铺满，纵向和道具大小按高度等比缩放。
 */
final class SceneView extends View {
    private static final int MAX_DRAWN = 60;
    private static final float[][] NIGHT_DOTS = {{75, 30, 1.5f}, {110, 74, 1.3f}, {160, 28, 1.6f}, {62, 58, 1.2f}, {238, 82, 1.4f}};
    private static final float[][] SNOW = {{20, 178, 1.4f}, {60, 185, 1.2f}, {200, 180, 1.4f}, {235, 188, 1.2f}, {95, 150, 1.2f}};
    private static final float[][] LEAVES = {{40, 104}, {165, 100}, {220, 98}};
    private static final float[][] BERRIES = {{22, 140, 1f}, {218, 130, 1.2f}, {60, 136, 0.8f}};
    private static final float[][] GRAPES_A = {{28, 20}, {34, 20}, {31, 25}, {25, 25}, {37, 25}, {28, 30}, {34, 30}, {31, 35}};
    private static final float[][] GRAPES_B = {{80, 20}, {86, 20}, {83, 25}, {77, 25}, {89, 25}, {83, 31}};
    private static final float[][] BUBBLES = {{20, 150, 4, 0}, {236, 160, 3, 4}, {60, 170, 2.5f, 8}};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] hills = {new Path(), new Path(), new Path()};
    private final Path p = new Path();
    private final RectF r = new RectF();
    private final long t0 = SystemClock.uptimeMillis();

    private Palette pal;
    private float sx = 1, s = 1;
    private int count;
    private long day;
    private long arriveAt = -1, wobbleAt = -1;
    private float jellyHalf;
    private boolean running;
    private float shadowK = 1;

    SceneView(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    void setPalette(Palette p) {
        pal = p;
        invalidate();
    }

    void setJellyHalfWidth(float px) { jellyHalf = px; }

    /** 果冻收起时影子跟着淡掉。 */
    void setShadow(float k) {
        if (k != shadowK) {
            shadowK = k;
            invalidate();
        }
    }

    void setCount(int n, long dayKey, boolean celebrate) {
        count = n;
        day = dayKey;
        if (celebrate) {
            long now = SystemClock.uptimeMillis();
            arriveAt = now;
            wobbleAt = now;
        }
        invalidate();
    }

    void setRunning(boolean on) {
        running = on;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        sx = w / 250f;
        s = h / 200f;
        hill(hills[0], 0, 118, 60, 92, 125, 110, 190, 128, 250, 100);
        hill(hills[1], 0, 146, 70, 124, 140, 140, 210, 156, 250, 132);
        hill(hills[2], 0, 172, 60, 160, 125, 170, 190, 180, 250, 164);
    }

    private void hill(Path h, float x0, float y0, float c1x, float c1y, float x1, float y1, float c2x, float c2y, float x2, float y2) {
        h.reset();
        h.moveTo(X(x0), Y(y0));
        h.quadTo(X(c1x), Y(c1y), X(x1), Y(y1));
        h.quadTo(X(c2x), Y(c2y), X(x2), Y(y2));
        h.lineTo(X(250), Y(200) + 2);
        h.lineTo(X(0), Y(200) + 2);
        h.close();
    }

    private float X(float x) { return x * sx; }
    private float Y(float y) { return y * s; }

    /** 以样图坐标 (ax, ay) 为锚点，之后在样图单位里画道具。 */
    private void at(Canvas c, float ax, float ay) {
        c.save();
        c.translate(X(ax), Y(ay));
        c.scale(s, s);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (pal == null) return;
        long now = SystemClock.uptimeMillis();
        float t = (now - t0) / 1000f;
        boolean motion = running && ValueAnimator.areAnimatorsEnabled();
        if (!motion) t = 0;

        c.drawColor(pal.sky);
        if (pal.day) drawDaySky(c);
        else drawNightSky(c, t);
        if (pal.flavor == Palette.LEMON) drawLemon(c);
        if (pal.flavor == Palette.GRAPE) drawGrapes(c, t);

        for (int i = 0; i < 3; i++) {
            float dy = wobble(now, i);
            c.save();
            c.translate(0, dy);
            fill.setColor(i == 0 ? pal.hill1 : i == 1 ? pal.hill2 : pal.hill3);
            c.drawPath(hills[i], fill);
            if (i == 0 && pal.flavor == Palette.MINT) drawLeaves(c);
            if (i == 1 && pal.flavor == Palette.STRAW) drawBerries(c);
            if (i == 2 && pal.flavor == Palette.MINT) drawSnow(c);
            c.restore();
        }

        fill.setColor(Palette.alpha(0xFF000000, 0.12f * shadowK));
        r.set(getWidth() / 2f - jellyHalf * 0.92f, Y(186), getWidth() / 2f + jellyHalf * 0.92f, Y(198));
        c.drawOval(r, fill);

        drawBubbles(c, t);
        boolean busy = drawEarned(c, now);

        if (running) {
            if (busy || now - wobbleAt < 700) postInvalidateOnAnimation();
            else if (motion) postInvalidateDelayed(50);
        }
    }

    private void drawNightSky(Canvas c, float t) {
        float tw = 0.65f + 0.35f * (float) Math.cos(t * Math.PI / 3);
        fill.setColor(Palette.alpha(0xFFFFF6D0, tw));
        sparkle(c, X(48), Y(82), 5 * s);
        sparkle(c, X(150), Y(62), 4 * s);
        for (float[] d : NIGHT_DOTS) c.drawCircle(X(d[0]), Y(d[1]), d[2] * s, fill);
        if (pal.flavor != Palette.LEMON) {
            fill.setColor(0xFFFFE7A0);
            c.drawCircle(X(188), Y(72), 15 * s, fill);
            fill.setColor(pal.sky);
            c.drawCircle(X(188) - 7 * s, Y(67), 13 * s, fill);
        }
    }

    private void drawDaySky(Canvas c) {
        if (pal.flavor != Palette.LEMON) {
            fill.setColor(0xFFFFC94D);
            c.drawCircle(X(188), Y(72), 15 * s, fill);
        }
        fill.setColor(0xF2FFFFFF);
        at(c, 52, 74);
        p.reset();
        p.moveTo(0, 0);
        p.quadTo(6, -12, 18, -6);
        p.quadTo(28, -10, 32, 0);
        p.quadTo(40, 1, 38, 8);
        p.lineTo(-6, 8);
        p.quadTo(-8, 1, 0, 0);
        c.drawPath(p, fill);
        c.restore();
        fill.setColor(0xC8FFFFFF);
        at(c, 138, 90);
        p.reset();
        p.moveTo(0, 0);
        p.quadTo(4, -8, 12, -4);
        p.quadTo(19, -7, 21, 0);
        p.quadTo(27, 1, 25, 6);
        p.lineTo(-5, 6);
        p.quadTo(-6, 1, 0, 0);
        c.drawPath(p, fill);
        c.restore();
    }

    private void drawLemon(Canvas c) {
        at(c, 188, 70);
        fill.setColor(0xFFFFE07A);
        c.drawCircle(0, 0, 19, fill);
        stroke.setColor(pal.day ? 0xFFFFF7D6 : 0xFFFFF3C0);
        stroke.setStrokeWidth(3);
        c.drawCircle(0, 0, 19, stroke);
        stroke.setColor(0xFFFFF3C0);
        stroke.setStrokeWidth(1.6f);
        for (int a = 0; a < 180; a += 60) {
            float dx = 17 * (float) Math.cos(Math.toRadians(a)), dy = 17 * (float) Math.sin(Math.toRadians(a));
            c.drawLine(-dx, -dy, dx, dy, stroke);
        }
        c.restore();
    }

    private void drawGrapes(Canvas c, float t) {
        c.save();
        c.scale(s, s);
        c.translate(0, 38);
        stroke.setColor(0xFF6BAF6B);
        stroke.setStrokeWidth(3);
        p.reset();
        p.moveTo(-5, 8);
        p.quadTo(40, 4, 60, 20);
        p.quadTo(80, 36, 95, 18);
        c.drawPath(p, stroke);
        fill.setColor(0xFF7CC47C);
        p.reset();
        p.moveTo(58, 18);
        p.quadTo(66, 10, 72, 18);
        p.quadTo(66, 24, 58, 18);
        c.drawPath(p, fill);
        cluster(c, GRAPES_A, 31, 16, 3.6f, pal.day ? 0xFF9A7BFF : 0xFFB79CFF, sway(t));
        cluster(c, GRAPES_B, 83, 17, 3.2f, pal.day ? 0xFF8463F0 : 0xFF9E80FF, sway(t + 2));
        c.restore();
    }

    private float sway(float t) {
        return 3f * (1 - (float) Math.cos(t * Math.PI / 6));
    }

    private void cluster(Canvas c, float[][] pts, float px, float py, float rad, int color, float deg) {
        c.save();
        c.rotate(deg, px, py);
        fill.setColor(color);
        for (float[] q : pts) c.drawCircle(q[0], q[1], rad, fill);
        c.restore();
    }

    private void drawLeaves(Canvas c) {
        for (float[] q : LEAVES) {
            at(c, q[0], q[1]);
            fill.setColor(0xFF4FD39F);
            p.reset();
            p.moveTo(0, 0);
            p.quadTo(5, -12, 12, -2);
            p.quadTo(6, 4, 0, 0);
            c.drawPath(p, fill);
            stroke.setColor(0xFF2E8F6F);
            stroke.setStrokeWidth(1.4f);
            c.drawLine(0, 0, -3, 5, stroke);
            c.restore();
        }
    }

    private void drawBerries(Canvas c) {
        for (float[] q : BERRIES) {
            at(c, q[0], q[1]);
            c.scale(q[2], q[2]);
            fill.setColor(0xFFFF5C8A);
            p.reset();
            p.moveTo(0, -4);
            p.quadTo(-9, -4, -8, 4);
            p.quadTo(-6, 12, 0, 16);
            p.quadTo(6, 12, 8, 4);
            p.quadTo(9, -4, 0, -4);
            c.drawPath(p, fill);
            fill.setColor(0xFF4FBF6F);
            p.reset();
            p.moveTo(-5, -5);
            p.lineTo(0, -2);
            p.lineTo(5, -5);
            p.lineTo(3, -1);
            p.lineTo(-3, -1);
            p.close();
            c.drawPath(p, fill);
            fill.setColor(0xFFFFE7A0);
            c.drawCircle(-2, 3, 0.9f, fill);
            c.drawCircle(3, 6, 0.9f, fill);
            c.restore();
        }
    }

    private void drawSnow(Canvas c) {
        fill.setColor(0xB3FFFFFF);
        for (float[] q : SNOW) c.drawCircle(X(q[0]), Y(q[1]), q[2] * s, fill);
    }

    private void drawBubbles(Canvas c, float t) {
        stroke.setColor(pal.jelly);
        stroke.setStrokeWidth(1.4f * s);
        for (float[] b : BUBBLES) {
            float pr = ((t + b[3]) % 11f) / 11f;
            float a = pr < 0.2f ? pr / 0.2f * 0.6f : 0.6f * (1 - (pr - 0.2f) / 0.8f);
            if (t == 0) a = 0.45f;
            stroke.setAlpha(Math.round(a * 255));
            float dy = t == 0 ? 0 : 40 - 200 * pr;
            c.drawCircle(X(b[0]), Y(b[1] + dy), b[2] * s, stroke);
        }
        stroke.setAlpha(255);
    }

    /** 画今晚攒下的星星/糖豆；最新一颗还在飞时返回 true。 */
    private boolean drawEarned(Canvas c, long now) {
        int n = Math.min(count, MAX_DRAWN);
        boolean busy = false;
        float jx = getWidth() / 2f, jy = Y(150);
        for (int i = 0; i < n; i++) {
            Random rnd = new Random(mixSeed(day * 7919L + i));
            float k = (i == count - 1 && arriveAt > 0) ? (now - arriveAt) / 800f : 1f;
            if (k < 1) busy = true;
            k = Math.max(0, Math.min(1, k));
            if (!pal.day) {
                float x = X(15 + rnd.nextFloat() * 220), y = Y(54 + rnd.nextFloat() * 42);
                float e = 1 - (1 - k) * (1 - k);
                float sc = k < 0.8f ? 0.2f + 1.2f * (k / 0.8f) : 1.4f - 0.4f * ((k - 0.8f) / 0.2f);
                fill.setColor(0xFFFFF6D0);
                sparkle(c, jx + (x - jx) * e, jy + (y - jy) * e, 5 * s * sc);
            } else {
                float x = X(12 + rnd.nextFloat() * 226), y = Y(188 + rnd.nextFloat() * 9);
                float rot = rnd.nextFloat() * 60 - 30;
                float dy;
                if (k < 0.7f) dy = -170 * (1 - (k / 0.7f) * (k / 0.7f));
                else if (k < 0.85f) dy = -8 * ((k - 0.7f) / 0.15f);
                else dy = -8 * (1 - (k - 0.85f) / 0.15f);
                c.save();
                c.translate(x, y + dy * s);
                c.rotate(rot);
                fill.setColor(Palette.CANDY[i % Palette.CANDY.length]);
                r.set(-5 * s, -3 * s, 5 * s, 3 * s);
                c.drawRoundRect(r, 3 * s, 3 * s, fill);
                c.restore();
            }
        }
        return busy;
    }

    /** 相邻种子打散，否则 Random 头几个数几乎一样，星星会排成一条线。 */
    private static long mixSeed(long z) {
        z *= 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        return z ^ (z >>> 27);
    }

    private float wobble(long now, int layer) {
        if (wobbleAt < 0) return 0;
        float k = (now - wobbleAt - layer * 50) / 550f;
        if (k <= 0 || k >= 1) return 0;
        return -6 * s * (float) Math.sin(k * Math.PI * 2.2) * (1 - k);
    }

    private void sparkle(Canvas c, float x, float y, float z) {
        p.reset();
        p.moveTo(x, y - z);
        p.lineTo(x + .3f * z, y - .3f * z);
        p.lineTo(x + z, y);
        p.lineTo(x + .3f * z, y + .3f * z);
        p.lineTo(x, y + z);
        p.lineTo(x - .3f * z, y + .3f * z);
        p.lineTo(x - z, y);
        p.lineTo(x - .3f * z, y - .3f * z);
        p.close();
        c.drawPath(p, fill);
    }
}
