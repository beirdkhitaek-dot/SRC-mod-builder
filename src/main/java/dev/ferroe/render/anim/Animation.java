package dev.ferroe.render.anim;

public class Animation {
    private final float durationMs;
    private final Easing easing;
    private float from;
    private float target;
    private long startNanos;

    public Animation(float durationMs, float initial) {
        this(durationMs, initial, Easing.EASE_OUT_CUBIC);
    }

    public Animation(float durationMs, float initial, Easing easing) {
        this.durationMs = durationMs;
        this.easing = easing;
        this.from = initial;
        this.target = initial;
        this.startNanos = System.nanoTime();
    }

    public void setTarget(float newTarget) {
        if (newTarget != target) {
            from = value();
            target = newTarget;
            startNanos = System.nanoTime();
        }
    }

    public void snapTo(float v) {
        from = v;
        target = v;
    }

    public float getTarget() { return target; }

    public float value() {
        float t = (System.nanoTime() - startNanos) / 1_000_000.0F / durationMs;
        return t >= 1.0F ? target : from + (target - from) * easing.apply(Math.max(t, 0.0F));
    }

    public boolean isDone() {
        return (System.nanoTime() - startNanos) / 1_000_000.0F >= durationMs;
    }
}
