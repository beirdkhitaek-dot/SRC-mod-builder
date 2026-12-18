package com.lifecity.core.job;

public enum Education {
    NONE("None", 0, 0), HIGH_SCHOOL("High school diploma", 400, 1), VOCATIONAL("Vocational certificate", 1200, 2),
    BACHELOR("Bachelor's degree", 3000, 3), MASTER("Master's / medical degree", 6000, 4);
    public final String label; public final long tuition; public final int level;
    Education(String label, long tuition, int level) { this.label = label; this.tuition = tuition; this.level = level; }
    public Education next() { Education[] v = values(); return level + 1 < v.length ? v[level + 1] : null; }
    public static Education of(int level) { Education[] v = values(); return v[Math.max(0, Math.min(v.length - 1, level))]; }
}
