package com.lifecity.core.job;

public final class Rank {
    public static final int[] XP = {0, 150, 500, 1200};
    public static final double[] WAGE_MULT = {1.0, 1.25, 1.6, 2.1};
    private Rank() {}
    public static int count() { return XP.length; }
}
