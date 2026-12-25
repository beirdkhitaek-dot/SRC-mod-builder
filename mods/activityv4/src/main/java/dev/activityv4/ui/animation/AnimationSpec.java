package dev.activityv4.ui.animation;

public record AnimationSpec(double durationMillis, EasingCurve easingCurve, AnimationCategory animationCategory) {
    public static final AnimationSpec QUICK_OUT = new AnimationSpec(110.0, EasingCurve.EASE_OUT_CUBIC, AnimationCategory.GUI);
    public static final AnimationSpec PRESS = new AnimationSpec(90.0, EasingCurve.EASE_OUT_QUAD, AnimationCategory.GUI);
    public static final AnimationSpec SOFT_FADE = new AnimationSpec(140.0, EasingCurve.SMOOTHSTEP, AnimationCategory.GUI);
    public static final AnimationSpec TOGGLE = new AnimationSpec(190.0, EasingCurve.EMPHASIZED, AnimationCategory.GUI);
    public static final AnimationSpec EXPAND = new AnimationSpec(240.0, EasingCurve.EMPHASIZED, AnimationCategory.GUI);
    public static final AnimationSpec STANDARD = new AnimationSpec(180.0, EasingCurve.EMPHASIZED, AnimationCategory.GUI);
    public static final AnimationSpec PROGRESS = new AnimationSpec(160.0, EasingCurve.EASE_OUT_CUBIC, AnimationCategory.GUI);
    public static final AnimationSpec SELECTION_SLIDE = new AnimationSpec(220.0, EasingCurve.EMPHASIZED, AnimationCategory.GUI);
    public static final AnimationSpec POPUP_OPEN = new AnimationSpec(170.0, EasingCurve.EMPHASIZED_DECELERATE, AnimationCategory.GUI);
    public static final AnimationSpec POPUP_CLOSE = new AnimationSpec(110.0, EasingCurve.EMPHASIZED_ACCELERATE, AnimationCategory.GUI);
    public static final AnimationSpec SCREEN_OPEN = new AnimationSpec(300.0, EasingCurve.EMPHASIZED_DECELERATE, AnimationCategory.GUI);
    public static final AnimationSpec SCREEN_CLOSE = new AnimationSpec(170.0, EasingCurve.EMPHASIZED_ACCELERATE, AnimationCategory.GUI);
    public static final AnimationSpec MODULE_REWRITE = new AnimationSpec(420.0, EasingCurve.EASE_OUT_CUBIC, AnimationCategory.MODULES);
    public static final AnimationSpec MODULE_REFLOW = new AnimationSpec(260.0, EasingCurve.EMPHASIZED, AnimationCategory.MODULES);
    public static final AnimationSpec HUD_ENTER = new AnimationSpec(320.0, EasingCurve.EMPHASIZED_DECELERATE, AnimationCategory.HUD);
    public static final AnimationSpec HUD_EXIT = new AnimationSpec(220.0, EasingCurve.EMPHASIZED_ACCELERATE, AnimationCategory.HUD);
    public static final AnimationSpec HUD_SLOT_MOVE = new AnimationSpec(260.0, EasingCurve.EMPHASIZED, AnimationCategory.HUD);
    public static final AnimationSpec WORLD_PULSE_SLOW = new AnimationSpec(1400.0, EasingCurve.EASE_IN_OUT_SINE, AnimationCategory.WORLD);
    public static final AnimationSpec WORLD_PULSE = new AnimationSpec(900.0, EasingCurve.EASE_IN_OUT_SINE, AnimationCategory.WORLD);
    public static final AnimationSpec CAMERA_EASE = new AnimationSpec(220.0, EasingCurve.EASE_OUT_CUBIC, AnimationCategory.CAMERA);

    public AnimationSpec {
        if (durationMillis < 0.0) {
            throw new IllegalArgumentException("millis < 0");
        }
    }

    public AnimationSpec scaledBy(double factor) {
        return new AnimationSpec(this.durationMillis * factor, this.easingCurve, this.animationCategory);
    }

    public AnimationSpec withDuration(double newMillis) {
        return new AnimationSpec(newMillis, this.easingCurve, this.animationCategory);
    }

    public AnimationSpec withCategory(AnimationCategory newCategory) {
        return new AnimationSpec(this.durationMillis, this.easingCurve, newCategory);
    }

    public AnimationSpec withEasing(EasingCurve newEasing) {
        return new AnimationSpec(this.durationMillis, newEasing, this.animationCategory);
    }

    public double getDurationMillis() {
        return this.durationMillis;
    }

    public EasingCurve getEasingCurve() {
        return this.easingCurve;
    }

    public AnimationCategory getAnimationCategory() {
        return this.animationCategory;
    }
}
