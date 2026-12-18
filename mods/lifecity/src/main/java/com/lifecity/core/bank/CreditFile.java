package com.lifecity.core.bank;

public final class CreditFile {
    public static final int MIN = 300, MAX = 850;
    public int score = 600;
    public int onTime, missed, defaults;
    public void adjust(int delta) { score = Math.max(MIN, Math.min(MAX, score + delta)); }
    public String rating() {
        if (score >= 780) return "Excellent"; if (score >= 700) return "Good"; if (score >= 620) return "Fair";
        if (score >= 520) return "Poor"; return "Very poor";
    }
}
