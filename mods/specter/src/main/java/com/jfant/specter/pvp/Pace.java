package com.jfant.specter.pvp;

import java.util.concurrent.ThreadLocalRandom;

/** Human-looking timing jitter. Ported unchanged from Specter's {@code pvp.Pace}. */
public final class Pace {
    private Pace() {
    }

    /** {@code base} ticks plus a bell-shaped random extra of up to {@code spread} ticks. */
    public static int ticks(int base, int spread) {
        if (spread <= 0) {
            return Math.max(0, base);
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double middle = (random.nextDouble() + random.nextDouble()) / 2.0;
        return Math.max(0, base + (int) Math.round(middle * spread));
    }

    /** True with the given chance in percent (0-100). */
    public static boolean chance(double percent) {
        return percent >= 100.0 || ThreadLocalRandom.current().nextDouble() * 100.0 < percent;
    }
}
