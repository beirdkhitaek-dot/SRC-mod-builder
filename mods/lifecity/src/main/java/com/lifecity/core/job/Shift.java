package com.lifecity.core.job;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Shift {
    public String jobId = "";
    public UUID workplace;
    public long startTick, deadlineTick;
    public int wrongAnswers;
    public final List<Task> tasks = new ArrayList<>();

    public int totalGoal() { int g = 0; for (Task t : tasks) g += t.goal; return g; }
    public int totalProgress() { int p = 0; for (Task t : tasks) p += Math.min(t.goal, t.progress); return p; }
    public boolean complete() { for (Task t : tasks) if (!t.done()) return false; return !tasks.isEmpty(); }
    public double fraction() { int g = totalGoal(); return g == 0 ? 0 : (double) totalProgress() / g; }
    public Task current() { for (Task t : tasks) if (!t.done()) return t; return null; }
}
