package com.lifecity.core.job;

public enum Skill {
    DRIVING("Driving"), MEDICAL("Medical"), TECH("Technology"), TRADES("Trades"), SERVICE("Customer service"),
    OUTDOORS("Outdoor work"), LAW("Law enforcement"), FLYING("Flying");
    public final String label;
    Skill(String label) { this.label = label; }
    /** Experience needed to reach {@code level} (1..100). */
    public static int xpForLevel(int level) { return level * level * 10; }
    public static int levelForXp(int xp) { int l = 0; while (l < 100 && xp >= xpForLevel(l + 1)) l++; return l; }
}
