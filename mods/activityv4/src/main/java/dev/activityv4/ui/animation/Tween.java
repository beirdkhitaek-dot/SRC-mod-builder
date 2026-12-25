package dev.activityv4.ui.animation;

public final class Tween {
    private AnimationSpec spec;
    private double startValue;
    private double targetValue;
    private double currentValue;
    private double startSeconds;
    private double durationSeconds;
    private double fullRange;
    private boolean running;

    public Tween(AnimationSpec spec, double initial) {
        this.spec = spec;
        this.targetValue = this.currentValue = initial;
        this.startValue = this.currentValue;
    }

    public static Tween forToggle(AnimationSpec spec, boolean initiallyOn) {
        return new Tween(spec, initiallyOn ? 1.0 : 0.0).withFullRange(1.0);
    }

    public Tween withFullRange(double range) {
        this.fullRange = Math.abs(range);
        return this;
    }

    public Tween withSpec(AnimationSpec newSpec) {
        this.spec = newSpec;
        return this;
    }

    public Tween retarget(double target) {
        return this.animateToAfter(target, this.spec, 0.0);
    }

    public Tween animateTo(double target, AnimationSpec newSpec) {
        return this.animateToAfter(target, newSpec, 0.0);
    }

    public Tween animateToAfter(double target, AnimationSpec newSpec, double delaySeconds) {
        if (target != this.targetValue || !this.running && this.currentValue != target) {
            double fromValue = this.sample();
            this.spec = newSpec;
            this.startValue = fromValue;
            this.targetValue = target;
            double fullDuration = AnimationClock.durationSecondsFor(newSpec);
            double distanceFraction = this.fullRange > 0.0 ? Math.min(1.0, Math.abs(target - fromValue) / this.fullRange) : 1.0;
            this.durationSeconds = fullDuration * (distanceFraction >= 1.0 ? 1.0 : Math.max(0.6, distanceFraction));
            this.startSeconds = AnimationClock.nowSeconds() + Math.max(0.0, delaySeconds);
            this.running = this.durationSeconds > 0.0 && fromValue != target;
            if (!this.running) {
                this.currentValue = target;
            }
            return this;
        }
        return this;
    }

    public Tween snapTo(double snapTarget) {
        this.targetValue = this.currentValue = snapTarget;
        this.startValue = this.currentValue;
        this.running = false;
        return this;
    }

    public double sample() {
        if (!this.running) {
            return this.currentValue;
        }
        double progress = (AnimationClock.nowSeconds() - this.startSeconds) / this.durationSeconds;
        if (progress >= 1.0) {
            this.running = false;
            this.currentValue = this.targetValue;
            return this.currentValue;
        }
        if (progress <= 0.0) {
            this.currentValue = this.startValue;
            return this.currentValue;
        }
        this.currentValue = this.startValue + (this.targetValue - this.startValue) * this.spec.easingCurve().ease(progress);
        return this.currentValue;
    }

    public float sampleFloat() {
        return (float)this.sample();
    }

    public double target() {
        return this.targetValue;
    }

    public boolean isSettled() {
        this.sample();
        return !this.running;
    }

    public boolean isAnimating() {
        return !this.isSettled();
    }
}
