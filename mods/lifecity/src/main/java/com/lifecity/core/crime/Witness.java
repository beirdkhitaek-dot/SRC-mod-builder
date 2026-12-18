package com.lifecity.core.crime;

import java.util.Random;

/** Probability model for witnesses. Personality traits are 0..100. */
public final class Witness {
    private Witness() {}
    /** Will this witness bother to call the police? */
    public static boolean willReport(int honesty, int bravery, int severity, Random r) {
        double p = 0.25 + honesty / 250.0 + severity * 0.08 + bravery / 600.0;
        return r.nextDouble() < Math.min(0.95, p);
    }
    /** Chance the witness can correctly name the culprit, falling with distance and darkness. */
    public static double accuracy(double distance, boolean dark, boolean knowsSuspect) {
        double a = 1.0 - distance / 40.0;
        if (dark) a *= 0.6;
        if (knowsSuspect) a = Math.min(1.0, a + 0.3);
        return Math.max(0.05, Math.min(1.0, a));
    }
    public static boolean canSee(double distance, boolean lineOfSight, double range) { return lineOfSight && distance <= range; }
}
