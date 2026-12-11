package com.tsibec.kacha;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * 果冻剪切按钮。按住压扁，松手弹回并咔嚓；按住超过 0.55 秒只复制不清空。
 * 表情：没字睡觉、有字睁眼、按住挤眼、剪完笑。
 */
final class JellyView extends View {
    interface Listener {
        void onCut();
        void onCopyOnly();
    }

    static final float W = 188, H = 72, EDGE = 6;
    private static final int SLEEP = 0, AWAKE = 1, SQUINT = 2, HAPPY = 3;
    private static final long LONG_PRESS_MS = 550;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path(), edge = new Path(), p = new Path();
    private final RectF r = new RectF();
    private final Spring scaleX = new Spring(1, Spring.BOUNCY), scaleY = new Spring(1, Spring.BOUNCY);

    private int jelly = Palette.JELLY[0], jellyDark = Palette.JELLY_DARK[0];
    private boolean hasText, pressed, longFired;
    private float downX, downY;
    private final int slop;
    private long happyUntil;
    private long lastFrame;
    private Listener listener;

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (!pressed) return;
            longFired = true;
            release();
            if (listener != null) listener.onCopyOnly();
        }
    };

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            float dt = (now - lastFrame) / 1000f;
            lastFrame = now;
            boolean a = scaleX.step(dt), b = scaleY.step(dt);
            setScaleX(scaleX.value);
            setScaleY(scaleY.value);
            if (a || b) postOnAnimation(this);
        }
    };

    JellyView(Context c, Typeface fun) {
        super(c);
        slop = android.view.ViewConfiguration.get(c).getScaledTouchSlop();
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setColor(Palette.FACE);
        text.setColor(Palette.FACE);
        text.setTypeface(fun);
        setContentDescription("咔嚓");
        setClickable(true);
    }

    void setListener(Listener l) { listener = l; }

    void setColors(int jelly, int dark) {
        this.jelly = jelly;
        jellyDark = dark;
        invalidate();
    }

    void setHasText(boolean has) {
        if (has != hasText) {
            hasText = has;
            invalidate();
        }
    }

    void celebrate() {
        happyUntil = SystemClock.uptimeMillis() + 1000;
        invalidate();
        postInvalidateDelayed(1010);
    }

    void shake() {
        float d = getResources().getDisplayMetrics().density;
        ObjectAnimator a = ObjectAnimator.ofFloat(this, "translationX", 0, -7 * d, 7 * d, -4 * d, 0);
        a.setDuration(350);
        a.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        setPivotX(w / 2f);
        setPivotY(h);
        float u = w / W;
        float bodyH = (H - EDGE) * u;
        float[] radii = {38 * u, 42 * u, 42 * u, 38 * u, 30 * u, 30 * u, 36 * u, 32 * u};
        body.reset();
        r.set(0, 0, w, bodyH);
        body.addRoundRect(r, radii, Path.Direction.CW);
        edge.reset();
        r.set(0, EDGE * u, w, bodyH + EDGE * u);
        edge.addRoundRect(r, radii, Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas c) {
        float u = getWidth() / W;
        fill.setColor(jellyDark);
        c.drawPath(edge, fill);
        fill.setColor(jelly);
        c.drawPath(body, fill);

        fill.setColor(0x80FFFFFF);
        r.set(18 * u, 10 * u, 48 * u, 20 * u);
        c.drawRoundRect(r, 5 * u, 5 * u, fill);
        fill.setColor(0x66FFFFFF);
        c.drawCircle(getWidth() - 27.5f * u, 17.5f * u, 3.5f * u, fill);

        text.setTextSize(24 * u);
        float tw = text.measureText("咔嚓");
        float total = 38 * u + 10 * u + tw;
        float x0 = (getWidth() - total) / 2f;
        float bodyH = (H - EDGE) * u;
        Paint.FontMetrics fm = text.getFontMetrics();
        c.drawText("咔嚓", x0 + 48 * u, bodyH / 2f - (fm.ascent + fm.descent) / 2f, text);

        c.save();
        c.translate(x0, (bodyH - 24 * u) / 2f);
        c.scale(u, u);
        drawFace(c, face());
        c.restore();
    }

    private int face() {
        if (pressed) return SQUINT;
        if (SystemClock.uptimeMillis() < happyUntil) return HAPPY;
        return hasText ? AWAKE : SLEEP;
    }

    private void drawFace(Canvas c, int f) {
        line.setStrokeWidth(2.4f);
        fill.setColor(Palette.FACE);
        p.reset();
        switch (f) {
            case SLEEP:
                p.moveTo(7, 10); p.lineTo(13, 10);
                p.moveTo(25, 10); p.lineTo(31, 10);
                p.moveTo(16, 18); p.lineTo(22, 18);
                break;
            case AWAKE:
                c.drawCircle(10, 9, 2.6f, fill);
                c.drawCircle(28, 9, 2.6f, fill);
                p.moveTo(14, 15); p.quadTo(19, 20, 24, 15);
                break;
            case SQUINT:
                p.moveTo(6, 6); p.lineTo(12, 10); p.lineTo(6, 14);
                p.moveTo(32, 6); p.lineTo(26, 10); p.lineTo(32, 14);
                p.moveTo(15, 18); p.quadTo(19, 15, 23, 18);
                break;
            default:
                p.moveTo(6, 11); p.quadTo(10, 5, 14, 11);
                p.moveTo(24, 11); p.quadTo(28, 5, 32, 11);
                p.moveTo(13, 15); p.quadTo(19, 22, 25, 15);
        }
        c.drawPath(p, line);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = true;
                longFired = false;
                // 用屏幕坐标：果冻按下时自己会缩放，控件内坐标会跟着变，量出来的距离不准
                downX = e.getRawX();
                downY = e.getRawY();
                springTo(1.14f, 0.78f, Spring.SNAPPY);
                postDelayed(longPress, LONG_PRESS_MS);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                // 手指拖动超过系统的「滑动门槛」就不算点：往回滑长文时果冻展开到手指底下，不能把字剪掉
                if (pressed && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > slop) release();
                return true;
            case MotionEvent.ACTION_UP:
                // 手机卡的时候一次快滑可能只有「按下」和「抬起」、中间没有移动，所以抬起时也量一次距离
                if (pressed && Math.hypot(e.getRawX() - downX, e.getRawY() - downY) > slop) {
                    release();
                    return true;
                }
                if (pressed && !longFired) {
                    release();
                    performClick();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                release();
                return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        if (listener != null) listener.onCut();
        return true;
    }

    private void release() {
        removeCallbacks(longPress);
        pressed = false;
        springTo(1f, 1f, Spring.BOUNCY);
        invalidate();
    }

    private void springTo(float x, float y, float[] preset) {
        scaleX.use(preset);
        scaleY.use(preset);
        scaleX.target = x;
        scaleY.target = y;
        lastFrame = SystemClock.uptimeMillis();
        removeCallbacks(frame);
        postOnAnimation(frame);
    }
}
