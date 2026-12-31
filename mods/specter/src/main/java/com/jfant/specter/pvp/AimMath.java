package com.jfant.specter.pvp;

/** Pure aim arithmetic: easing toward a target, mouse-count conversion, angle wrapping. Ported from Specter's {@code pvp.AimMath}. */
public final class AimMath {
    private static final double EASE_RATE = 12.0;

    private AimMath() {
    }

    /** How far to turn this step: eases toward {@code error}, never faster than {@code degreesPerSecond}. */
    public static double step(double error, double degreesPerSecond, double seconds) {
        if (seconds <= 0.0 || degreesPerSecond <= 0.0) {
            return 0.0;
        }
        double eased = error * (1.0 - Math.exp(-EASE_RATE * seconds));
        double cap = degreesPerSecond * seconds;
        return Math.max(-cap, Math.min(cap, eased));
    }

    /**
     * Converts degrees into whole mouse counts, keeping the leftover fraction as carry for the next frame.
     * Returns {whole counts, new carry}.
     */
    public static double[] counts(double degrees, double carry, double degreesPerCount) {
        if (degreesPerCount <= 0.0) {
            return new double[]{0.0, 0.0};
        }
        double total = degrees + carry;
        long whole = (long) (total / degreesPerCount);
        return new double[]{whole, total - whole * degreesPerCount};
    }

    /** Shortest signed difference between two yaw angles, in degrees, in (-180, 180]. */
    public static double wrap(double from, double to) {
        double d = (to - from) % 360.0;
        if (d > 180.0) {
            d -= 360.0;
        }
        if (d <= -180.0) {
            d += 360.0;
        }
        return d;
    }

    /** True when a correction and the hand's own movement do not fight each other. */
    public static boolean withHand(double correction, double handDelta) {
        return handDelta == 0.0 || correction == 0.0 || Math.signum(correction) == Math.signum(handDelta);
    }
}
