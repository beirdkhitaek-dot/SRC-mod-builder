package com.lifecity.core.job;

import java.util.Random;
import java.util.UUID;

/** Generates shifts and evaluates them: pay, experience, performance, promotion, warnings and termination. */
public final class ShiftEngine {
    public enum Outcome { OK, PROMOTED, WARNED, FIRED }
    public static final int FIRE_AT_WARNINGS = 3;
    private ShiftEngine() {}

    public static Shift start(JobDef job, Employment emp, Random rnd, long nowTick, long shiftTicks, UUID workplace) {
        Shift s = new Shift();
        s.jobId = job.id; s.workplace = workplace; s.startTick = nowTick; s.deadlineTick = nowTick + shiftTicks;
        double scale = 1.0 + 0.2 * emp.rank;
        for (TaskTemplate t : job.tasks) {
            Task k = new Task();
            k.kind = t.kind(); k.label = t.label(); k.target = t.target(); k.xp = t.xp();
            int base = t.min() + (t.max() > t.min() ? rnd.nextInt(t.max() - t.min() + 1) : 0);
            k.goal = Math.max(1, (int) Math.round(base * scale));
            s.tasks.add(k);
        }
        return s;
    }

    /** Gross pay before tax. Completing everything pays in full; partial work pays a reduced share. */
    public static long grossPay(JobDef job, Employment emp, Shift shift, double wageMult) {
        double frac = shift.fraction();
        double perf = 0.85 + 0.30 * Math.max(0, Math.min(100, emp.performance)) / 100.0;
        double pay = job.shiftWage * Rank.WAGE_MULT[Math.max(0, Math.min(3, emp.rank))] * wageMult * (0.35 + 0.65 * frac) * perf;
        return Math.max(0, Math.round(pay));
    }

    public static int earnedXp(Shift shift) {
        int xp = 0;
        for (Task t : shift.tasks) { double f = Math.min(1.0, (double) t.progress / Math.max(1, t.goal)); xp += (int) Math.round(t.xp * t.goal * 0.25 * f); }
        return xp;
    }

    /** Apply the consequences of a finished (or timed-out) shift to the employment record. */
    public static Outcome finish(Employment emp, Shift shift, long day) {
        double f = shift.fraction();
        emp.shifts++; emp.lastShiftDay = day;
        emp.xp += earnedXp(shift);
        int delta = f >= 1.0 ? 4 : f >= 0.5 ? 0 : f > 0 ? -6 : -10;
        delta -= Math.min(10, shift.wrongAnswers * 2);
        emp.performance = Math.max(0, Math.min(100, emp.performance + delta));
        if (emp.performance < 35) {
            emp.warnings++; emp.performance = 50;
            if (emp.warnings >= FIRE_AT_WARNINGS) return Outcome.FIRED;
            return Outcome.WARNED;
        }
        if (emp.rank < Rank.count() - 1 && emp.xp >= Rank.XP[emp.rank + 1] && emp.performance >= 60) { emp.rank++; return Outcome.PROMOTED; }
        return Outcome.OK;
    }

    /** Unemployment benefit for a day, limited to the first 10 days after losing a job. */
    public static long benefit(Employment emp, long today) {
        if (emp.employed() || emp.firedDay < 0) return 0;
        long since = today - emp.firedDay;
        return since >= 1 && since <= 10 ? 40 : 0;
    }
}
