package com.lifecity.core.job;

/** Progressive income tax per payment: 8% up to $300, 14% to $800, 20% above. */
public final class Tax {
    private Tax() {}
    public static long income(long gross) {
        if (gross <= 0) return 0;
        double t = Math.min(gross, 300) * 0.08;
        if (gross > 300) t += (Math.min(gross, 800) - 300) * 0.14;
        if (gross > 800) t += (gross - 800) * 0.20;
        return Math.round(t);
    }
    public static long sales(long amount, int pct) { return amount <= 0 ? 0 : Math.round(amount * pct / 100.0); }
}
