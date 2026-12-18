package com.lifecity.core.needs;

/** Player/citizen needs. All values are 0..100 where 100 is best, except stress where 0 is best. */
public final class Needs {
    public double food = 85, water = 85, energy = 100, hygiene = 90, stress = 10;

    /** Rates are per game hour at multiplier 1.0. */
    public record Rates(double food, double water, double energy, double hygiene, double sleepRecovery) {
        public static final Rates DEFAULT = new Rates(2.5, 3.5, 2.5, 1.6, 12.0);
    }

    /** Advance by {@code hours} game hours. {@code mult} scales decay (0 disables needs entirely). */
    public void tick(double hours, double mult, Rates r, boolean sleeping, boolean working) {
        if (mult <= 0 || hours <= 0) return;
        double m = mult * hours;
        food = clamp(food - r.food() * m * (sleeping ? 0.4 : working ? 1.2 : 1.0));
        water = clamp(water - r.water() * m * (sleeping ? 0.4 : working ? 1.2 : 1.0));
        hygiene = clamp(hygiene - r.hygiene() * m * (working ? 1.3 : 1.0));
        if (sleeping) energy = clamp(energy + r.sleepRecovery() * hours);
        else energy = clamp(energy - r.energy() * m * (working ? 1.3 : 1.0));
        boolean bad = food < 25 || water < 25 || energy < 20 || hygiene < 15;
        stress = clamp(stress + (bad ? 3.0 : -1.5) * hours * Math.max(0.2, mult));
    }

    public void eat(double amount) { food = clamp(food + amount); }
    public void drink(double amount) { water = clamp(water + amount); }
    public void rest(double amount) { energy = clamp(energy + amount); }
    public void wash(double amount) { hygiene = clamp(hygiene + amount); }
    public void relax(double amount) { stress = clamp(stress - amount); }

    /** 0 = fine, 1 = uncomfortable, 2 = poor, 3 = critical. Used for mild gameplay effects (never lethal). */
    public int severity() {
        double worst = Math.min(Math.min(food, water), Math.min(energy, hygiene + 20));
        if (worst < 5) return 3; if (worst < 15) return 2; if (worst < 30) return 1; return 0;
    }
    public boolean smelly() { return hygiene < 20; }

    private static double clamp(double v) { return Math.max(0, Math.min(100, v)); }
}
