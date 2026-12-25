package dev.activityv4.ui.animation;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.LongSupplier;

public final class AnimationClock {
    public static final double MAX_FRAME_DELTA_SECONDS = 0.1;
    public static final double REDUCED_MOTION_MAX_MILLIS = 90.0;
    private static LongSupplier nanoTimeSource = System::nanoTime;
    private static long lastFrameNanos;
    private static double elapsedSeconds;
    private static double frameDeltaSeconds;
    private static long frameCount;
    private static boolean animationsEnabled;
    private static boolean reducedMotion;
    private static double speedMultiplier;
    private static double motionIntensity;
    private static final Map<AnimationCategory, Boolean> CATEGORY_TOGGLES;

    private AnimationClock() {
    }

    public static void beginFrame() {
        long frameNanos = nanoTimeSource.getAsLong();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = frameNanos;
        }
        frameDeltaSeconds = Math.clamp((double)(frameNanos - lastFrameNanos) / 1.0E9, 0.0, 0.1);
        lastFrameNanos = frameNanos;
        elapsedSeconds += frameDeltaSeconds;
        ++frameCount;
        AnimationRegistry.pruneExpired();
    }

    public static double nowSeconds() {
        return elapsedSeconds;
    }

    public static double deltaSeconds() {
        return frameDeltaSeconds;
    }

    public static long frameNumber() {
        return frameCount;
    }

    public static void configure(boolean enabled, double speedSetting, double intensitySetting, boolean reduceMotion) {
        animationsEnabled = enabled;
        speedMultiplier = Math.clamp(speedSetting, 0.1, 10.0);
        motionIntensity = Math.clamp(intensitySetting, 0.0, 2.0);
        reducedMotion = reduceMotion;
    }

    public static void setCategoryEnabled(AnimationCategory category, boolean categoryEnabled) {
        CATEGORY_TOGGLES.put(category, categoryEnabled);
    }

    public static boolean isCategoryEnabled(AnimationCategory category) {
        return animationsEnabled && CATEGORY_TOGGLES.getOrDefault((Object)category, true) != false;
    }

    public static boolean isReducedMotion() {
        return reducedMotion;
    }

    public static double speed() {
        return speedMultiplier;
    }

    public static double durationSecondsFor(AnimationSpec spec) {
        if (!AnimationClock.isCategoryEnabled(spec.animationCategory())) {
            return 0.0;
        }
        double millis = spec.durationMillis() / speedMultiplier;
        if (reducedMotion) {
            millis = Math.min(millis, 90.0);
        }
        return millis / 1000.0;
    }

    public static double motionScale(AnimationCategory category) {
        return AnimationClock.isCategoryEnabled(category) && !reducedMotion ? motionIntensity : 0.0;
    }

    public static double staggerDelaySeconds(int itemIndex, double stepMillis, AnimationCategory category) {
        return AnimationClock.isCategoryEnabled(category) && !reducedMotion ? (double)itemIndex * stepMillis / 1000.0 / speedMultiplier : 0.0;
    }

    static void setTimeSource(LongSupplier timeSource) {
        nanoTimeSource = timeSource;
        lastFrameNanos = 0L;
        elapsedSeconds = 0.0;
        frameDeltaSeconds = 0.0;
        frameCount = 0L;
    }

    static void resetClock() {
        AnimationClock.setTimeSource(System::nanoTime);
        AnimationClock.configure(true, 1.0, 1.0, false);
        CATEGORY_TOGGLES.clear();
        AnimationRegistry.resetRegistry();
    }

    static {
        animationsEnabled = true;
        speedMultiplier = 1.0;
        motionIntensity = 1.0;
        CATEGORY_TOGGLES = new EnumMap<AnimationCategory, Boolean>(AnimationCategory.class);
    }
}
