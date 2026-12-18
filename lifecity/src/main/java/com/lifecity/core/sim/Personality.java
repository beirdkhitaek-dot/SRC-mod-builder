package com.lifecity.core.sim;

import java.util.Random;

/** Traits 0..100 that drive reports to police, spending, friendliness and routines. */
public final class Personality {
    public int honesty = 50, bravery = 50, sociability = 50, diligence = 50, thrift = 50;
    public static Personality random(Random r) {
        Personality p = new Personality();
        p.honesty = trait(r); p.bravery = trait(r); p.sociability = trait(r); p.diligence = trait(r); p.thrift = trait(r);
        return p;
    }
    private static int trait(Random r) { return Math.max(0, Math.min(100, (int) Math.round(50 + r.nextGaussian() * 22))); }
    public String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append(sociability > 65 ? "outgoing" : sociability < 35 ? "reserved" : "easy-going");
        if (honesty > 70) sb.append(", honest"); else if (honesty < 30) sb.append(", shifty");
        if (bravery > 70) sb.append(", brave"); else if (bravery < 30) sb.append(", timid");
        if (diligence > 70) sb.append(", hard-working");
        return sb.toString();
    }
}
