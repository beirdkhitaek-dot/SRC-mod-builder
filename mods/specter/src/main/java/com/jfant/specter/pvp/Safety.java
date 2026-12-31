package com.jfant.specter.pvp;

/**
 * How careful the crystal and anchor macros are about their own blast. Ported from Specter's {@code pvp.Safety}.
 * The two self-damage constants are copied from upstream's {@code BlastMath} (that class is not ported yet), so
 * this file does not depend on it.
 */
public enum Safety {
    Off("Off"),
    AntiSuicide("Anti-suicide"),
    Strict("Strict");

    /** Upstream {@code BlastMath.SELF_SCALE}: how much of a blast's damage is assumed to land on you. */
    static final float SELF_SCALE = 1.15F;
    /** Upstream {@code BlastMath.SELF_MARGIN}: health kept back on top of the scaled blast. */
    static final float SELF_MARGIN = 2.0F;

    private final String title;

    Safety(String title) {
        this.title = title;
    }

    /** Whether a blast of {@code damage} on you is acceptable: under the cap, and not lethal (with a margin) unless Off. */
    public boolean safe(float damage, float maxSelf, float healthWithAbsorption) {
        if (damage > maxSelf) {
            return false;
        }
        return switch (this) {
            case Off -> true;
            case AntiSuicide -> damage * SELF_SCALE + SELF_MARGIN < healthWithAbsorption;
            case Strict -> damage * 1.4F + 6.0F < healthWithAbsorption;
        };
    }

    @Override
    public String toString() {
        return this.title;
    }
}
