package com.tsibec.kacha;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** 设置里的开关，滑块带一点回弹。 */
final class ToggleView extends View {
    interface Listener {
        void onToggle(boolean on);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Spring knob;
    private int onColor, offColor;
    private boolean on;
    private long last;
    private Listener listener;

    ToggleView(Context c, boolean on, String label) {
        super(c);
        this.on = on;
        knob = new Spring(on ? 1 : 0, Spring.BOUNCY);
        setContentDescription(label);
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                set(!ToggleView.this.on);
                if (listener != null) listener.onToggle(ToggleView.this.on);
            }
        });
    }

    void setListener(Listener l) { listener = l; }

    void setColors(int onColor, int offColor) {
        this.onColor = onColor;
        this.offColor = offColor;
        invalidate();
    }

    private void set(boolean v) {
        on = v;
        knob.target = v ? 1 : 0;
        last = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        boolean moving = knob.step((now - last) / 1000f);
        last = now;
        float k = Math.max(0, Math.min(1, knob.value));
        float h = getHeight(), w = getWidth();
        r.set(0, 0, w, h);
        paint.setColor(Palette.mix(offColor, onColor, k));
        c.drawRoundRect(r, h / 2, h / 2, paint);
        paint.setColor(0xFFFFFFFF);
        float pad = h * 0.14f, rad = h / 2 - pad;
        c.drawCircle(pad + rad + (w - 2 * (pad + rad)) * knob.value, h / 2, rad, paint);
        if (moving) postInvalidateOnAnimation();
    }
}
