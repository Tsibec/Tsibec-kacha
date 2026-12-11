package com.tsibec.kacha;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 咔嚓时从果冻里蹦出来的碎纸屑。 */
final class ConfettiView extends View {
    private static final long LIFE_MS = 750;

    private static final class Bit {
        float x, y, dx, dy, spin;
        int color;
        long start;
    }

    private final List<Bit> bits = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Random rnd = new Random();
    private final float d;

    ConfettiView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);
    }

    void burst(float x, float y, int[] colors) {
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < 16; i++) {
            Bit b = new Bit();
            double a = rnd.nextDouble() * Math.PI * 2;
            float dist = (60 + rnd.nextFloat() * 70) * d;
            b.x = x;
            b.y = y;
            b.dx = (float) Math.cos(a) * dist;
            b.dy = (float) Math.sin(a) * dist;
            b.spin = dist / d * 4;
            b.color = colors[i % colors.length];
            b.start = now;
            bits.add(b);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        for (int i = bits.size() - 1; i >= 0; i--) {
            Bit b = bits.get(i);
            float k = (now - b.start) / (float) LIFE_MS;
            if (k >= 1) {
                bits.remove(i);
                continue;
            }
            float e = 1 - (1 - k) * (1 - k) * (1 - k);
            c.save();
            c.translate(b.x + b.dx * e, b.y + b.dy * e);
            c.rotate(b.spin * e);
            paint.setColor(b.color);
            paint.setAlpha(Math.round((1 - k) * 255));
            r.set(-4 * d, -4 * d, 4 * d, 4 * d);
            c.drawRoundRect(r, 3 * d, 3 * d, paint);
            c.restore();
        }
        if (!bits.isEmpty()) postInvalidateOnAnimation();
    }
}
