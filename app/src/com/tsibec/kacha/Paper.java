package com.tsibec.kacha;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ScrollView;

/** 首页纸张相关的几个小部件：点格纸、上下渐隐、能拖的滚动条、会避开顶栏的滚动容器。 */
final class Paper {
    private Paper() { }

    /** 点格纸。top 是纸的上边（会随收起移动），shift 让点跟着文字一起滚。 */
    static final class Dots extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path clip = new Path();
        private final float radius, gap, dot;
        private int bg = Color.WHITE, dotColor = Color.LTGRAY;
        private float top, shift;

        Dots(float radius, float gap, float dot) {
            this.radius = radius;
            this.gap = gap;
            this.dot = dot;
        }

        void setColors(int bg, int dotColor) {
            this.bg = bg;
            this.dotColor = dotColor;
            invalidateSelf();
        }

        void setTop(float top, float shift) {
            if (top == this.top && shift == this.shift) return;
            this.top = top;
            this.shift = shift;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            r.set(b.left, b.top + top, b.right, b.bottom);
            if (r.height() <= 0) return;
            paint.setColor(bg);
            c.drawRoundRect(r, radius, radius, paint);
            c.save();
            clip.reset();
            clip.addRoundRect(r, radius, radius, Path.Direction.CW);
            c.clipPath(clip);
            paint.setColor(dotColor);
            float y0 = r.top + gap / 2 - (shift % gap);
            for (float y = y0; y < r.bottom; y += gap)
                for (float x = r.left + gap / 2; x < r.right; x += gap) c.drawCircle(x, y, dot, paint);
            c.restore();
        }

        @Override
        public void setAlpha(int a) { }

        @Override
        public void setColorFilter(android.graphics.ColorFilter f) { }

        @Override
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** 纸色渐隐条：atTop 为真时上实下透（压在顶栏下面），否则上透下实（垫在底栏后面）。圆角跟纸一样。 */
    static final class Fade extends View {
        private final boolean atTop;
        private final float radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final RectF r = new RectF();
        private int color;

        Fade(Context c, boolean atTop, float radius) {
            super(c);
            this.atTop = atTop;
            this.radius = radius;
        }

        void setColor(int color) {
            this.color = color;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            int solid = color, clear = color & 0x00FFFFFF;
            paint.setShader(new LinearGradient(0, 0, 0, h, atTop ? solid : clear, atTop ? clear : solid, Shader.TileMode.CLAMP));
            clip.reset();
            if (atTop) {
                r.set(0, 0, w, h + radius * 2);
            } else {
                r.set(0, -radius * 2, w, h);
            }
            clip.addRoundRect(r, radius, radius, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            c.drawRect(0, 0, w, h, paint);
            c.restore();
        }
    }

    /** 滚动时如果光标被顶栏或底栏挡住，多滚一点让它露出来。 */
    static final class Scroll extends ScrollView {
        int coverTop, coverBottom;

        Scroll(Context c) { super(c); }

        @Override
        protected int computeScrollDeltaToGetChildRectOnScreen(Rect rect) {
            Rect r = new Rect(rect);
            r.top -= coverTop;
            r.bottom += coverBottom;
            return super.computeScrollDeltaToGetChildRectOnScreen(r);
        }
    }

    /** 右边那根能按住拖的细条。滚动时出现，停 1.2 秒后淡出；拖的时候旁边显示读到百分之几。 */
    static final class Thumb extends View {
        private final ScrollView sv;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final float d;
        private float trackTop, trackBottomInset, grab, shown;
        private boolean dragging;
        private int color = 0xFF6EDDB8, bubble = 0xFF0F2427;
        private final Runnable fadeOut = () -> fadeTo(0);
        private Runnable onDragLog;

        Thumb(Context c, ScrollView sv) {
            super(c);
            this.sv = sv;
            d = c.getResources().getDisplayMetrics().density;
            label.setTextSize(11 * d);
            label.setTextAlign(Paint.Align.CENTER);
        }

        void setColors(int thumb, int bubbleBg) {
            color = thumb;
            bubble = bubbleBg;
            invalidate();
        }

        void setTrack(float top, float bottomInset) {
            trackTop = top;
            trackBottomInset = bottomInset;
            invalidate();
        }

        void setOnDrag(Runnable r) { onDragLog = r; }

        private int range() {
            View ch = sv.getChildCount() > 0 ? sv.getChildAt(0) : null;
            return ch == null ? 0 : Math.max(0, ch.getHeight() - sv.getHeight());
        }

        void onScrolled() {
            if (range() <= 0) {
                fadeTo(0);
                return;
            }
            fadeTo(1);
            removeCallbacks(fadeOut);
            if (!dragging) postDelayed(fadeOut, 1200);
            invalidate();
        }

        private void fadeTo(float target) {
            if (shown == target) return;
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(shown, target);
            a.setDuration(target > 0 ? 120 : 360);
            a.addUpdateListener(v -> {
                shown = (float) v.getAnimatedValue();
                invalidate();
            });
            a.start();
        }

        private float trackLen() { return getHeight() - trackBottomInset - trackTop; }

        private float thumbLen() {
            View ch = sv.getChildAt(0);
            float len = trackLen() * sv.getHeight() / Math.max(1f, ch.getHeight());
            return Math.max(40 * d, Math.min(len, trackLen() * 0.5f));
        }

        private float thumbPos() {
            int rg = range();
            float f = rg <= 0 ? 0 : sv.getScrollY() / (float) rg;
            return trackTop + (trackLen() - thumbLen()) * f;
        }

        float fraction() {
            int rg = range();
            return rg <= 0 ? 0 : sv.getScrollY() / (float) rg;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (shown <= 0.01f || range() <= 0 || trackLen() < 60 * d) return;
            float w = dragging ? 7 * d : 5 * d;
            float x1 = getWidth() - 5 * d, x0 = x1 - w;
            float y = thumbPos(), len = thumbLen();
            paint.setColor(Palette.alpha(color, 0.85f * shown));
            r.set(x0, y, x1, y + len);
            c.drawRoundRect(r, w / 2, w / 2, paint);
            if (dragging) {
                String s = Math.round(fraction() * 100) + "%";
                float tw = label.measureText(s) + 14 * d, th = 20 * d;
                float cx = x0 - 10 * d - tw / 2, cy = Math.max(trackTop + th / 2, Math.min(y + len / 2, trackTop + trackLen() - th / 2));
                paint.setColor(bubble);
                r.set(cx - tw / 2, cy - th / 2, cx + tw / 2, cy + th / 2);
                c.drawRoundRect(r, th / 2, th / 2, paint);
                label.setColor(color);
                Paint.FontMetrics fm = label.getFontMetrics();
                c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2, label);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    if (shown < 0.05f || range() <= 0) return false;
                    if (e.getX() < getWidth() - 32 * d) return false;
                    float y = thumbPos();
                    if (e.getY() < y - 18 * d || e.getY() > y + thumbLen() + 18 * d) return false;
                    dragging = true;
                    grab = e.getY() - y;
                    removeCallbacks(fadeOut);
                    getParent().requestDisallowInterceptTouchEvent(true);
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (!dragging) return false;
                    float span = trackLen() - thumbLen();
                    float f = span <= 0 ? 0 : (e.getY() - grab - trackTop) / span;
                    f = Math.max(0, Math.min(1, f));
                    sv.scrollTo(0, Math.round(f * range()));
                    if (onDragLog != null) onDragLog.run();
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    postDelayed(fadeOut, 1200);
                    invalidate();
                    return true;
            }
            return false;
        }
    }
}
