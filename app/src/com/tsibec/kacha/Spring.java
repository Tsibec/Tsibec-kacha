package com.tsibec.kacha;

/**
 * 弹簧动画。参数是常见的四档弹簧（刚度、阻尼、质量）：
 * SNAPPY 用于按下，BOUNCY 用于松手回弹和开关。
 */
final class Spring {
    static final float[] SNAPPY = {600f, 30f, 0.6f};
    static final float[] BOUNCY = {400f, 25f, 0.8f};
    static final float[] GENTLE = {220f, 24f, 1.0f};

    float value, velocity, target;
    private float k, c, m;

    Spring(float start, float[] preset) {
        value = target = start;
        use(preset);
    }

    void use(float[] preset) {
        k = preset[0];
        c = preset[1];
        m = preset[2];
    }

    /** 往前推 dt 秒；还在动就返回 true。 */
    boolean step(float dt) {
        dt = Math.min(dt, 1f / 30f);
        int n = 4;
        float h = dt / n;
        for (int i = 0; i < n; i++) {
            float f = -k * (value - target) - c * velocity;
            velocity += f / m * h;
            value += velocity * h;
        }
        if (Math.abs(velocity) < 0.002f && Math.abs(value - target) < 0.0008f) {
            value = target;
            velocity = 0;
            return false;
        }
        return true;
    }

    boolean moving() {
        return value != target || velocity != 0;
    }
}
