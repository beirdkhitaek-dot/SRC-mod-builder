package com.lifecity.core.crime;

import java.util.List;
import java.util.Random;

/** Fines, bail, sentencing and trials. */
public final class Justice {
    public enum Plea { GUILTY, NOT_GUILTY }
    public record Verdict(boolean guilty, long fine, int jailSeconds, String summary) {}
    private Justice() {}

    public static long fineFor(CrimeType t, int priors) { return Math.round(t.baseFine * (1.0 + Math.min(10, priors) * 0.1)); }
    public static long bail(long totalFine) { return Math.max(100, totalFine / 2); }

    public static Verdict decide(List<CrimeEvent> charges, int priors, Plea plea, Random r) {
        if (charges.isEmpty()) return new Verdict(false, 0, 0, "No charges. Case dismissed.");
        long fine = 0; int minutes = 0; int evidence = 0;
        for (CrimeEvent c : charges) { fine += fineFor(c.type, priors); minutes += c.type.jailMinutes; evidence = Math.max(evidence, c.evidence); }
        minutes = Math.min(15, minutes);
        if (plea == Plea.GUILTY) return new Verdict(true, Math.round(fine * 0.7), (int) Math.round(minutes * 60 * 0.6), "You pleaded guilty. Sentence reduced.");
        double convict = Math.max(0.15, Math.min(0.95, 0.25 + evidence / 100.0 * 0.7));
        if (r.nextDouble() < convict) return new Verdict(true, fine, minutes * 60, "Found guilty.");
        return new Verdict(false, 0, 0, "Not guilty: the evidence was not strong enough.");
    }
}
