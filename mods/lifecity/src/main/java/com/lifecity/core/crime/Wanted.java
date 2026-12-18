package com.lifecity.core.crime;

/** Converts police "heat" on a suspect into a 0..5 wanted level and handles decay. */
public final class Wanted {
    private static final double[] THRESHOLDS = {1.0, 6.0, 14.0, 28.0, 50.0};
    private Wanted() {}
    public static int level(double heat) { int l = 0; for (double t : THRESHOLDS) if (heat >= t) l++; return l; }
    /** Decay applied each minute the suspect has not been seen by police. */
    public static double decay(double heat, boolean seenRecently) { return seenRecently ? heat : Math.max(0, heat * 0.93 - 0.3); }
    public static double heatFor(CrimeType t, double certainty) { return t.heat * Math.max(0.1, Math.min(1.0, certainty)); }
}
