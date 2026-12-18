package com.lifecity.core.health;

public final class Injury {
    public InjuryType type = InjuryType.BRUISE;
    public int severity = 1;
    public long tick;
    public Injury() {}
    public Injury(InjuryType type, int severity, long tick) { this.type = type; this.severity = Math.max(1, Math.min(3, severity)); this.tick = tick; }
}
