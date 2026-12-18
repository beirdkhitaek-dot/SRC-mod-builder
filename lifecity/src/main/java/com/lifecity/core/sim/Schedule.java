package com.lifecity.core.sim;

import com.lifecity.core.job.JobDef;
import com.lifecity.core.poi.PoiType;
import java.util.UUID;

/** Daily routine. Minecraft day tick 0 corresponds to 06:00. */
public final class Schedule {
    public record Shift(double start, double length) {}
    private Schedule() {}

    public static double hourF(long dayTick) { return ((Math.floorMod(dayTick, 24000L) / 1000.0) + 6.0) % 24.0; }
    public static int hour(long dayTick) { return (int) hourF(dayTick); }
    public static boolean weekend(long dayIndex) { long d = Math.floorMod(dayIndex, 7L); return d >= 5; }

    private static boolean essential(JobDef j) {
        if (j == null) return false;
        PoiType s = j.site;
        return s == PoiType.POLICE_STATION || s == PoiType.FIRE_STATION || s == PoiType.HOSPITAL || s == PoiType.SUPERMARKET || s == PoiType.CONVENIENCE
            || s == PoiType.RESTAURANT || s == PoiType.GAS_STATION || s == PoiType.AIRPORT || s == PoiType.BUS_DEPOT || s == PoiType.TAXI_STAND || s == PoiType.HOTEL;
    }

    public static Shift shiftOf(UUID id, JobDef j) {
        if (j == null) return null;
        int h = Math.floorMod((int) (id.getLeastSignificantBits() ^ (id.getMostSignificantBits() >>> 7)), 3);
        return switch (j.site) {
            case POLICE_STATION, FIRE_STATION, HOSPITAL -> new Shift(new double[]{6, 14, 22}[h], 8);
            case RESTAURANT -> new Shift(11, 8);
            case SUPERMARKET, CONVENIENCE, CLOTHING, MALL -> new Shift(9, 8);
            case GAS_STATION, HOTEL, AIRPORT, BUS_DEPOT, TAXI_STAND -> new Shift(new double[]{6, 14, 8}[h], 8);
            case FACTORY, MINE, FARM, CONSTRUCTION_SITE -> new Shift(6, 8);
            case SCHOOL, UNIVERSITY -> new Shift(8, 7);
            default -> new Shift(9, 8);
        };
    }

    /** What the citizen is doing at {@code hour} on {@code dayIndex}. */
    public static Activity at(UUID id, JobDef job, int sociability, long dayIndex, double hour) {
        boolean works = job != null && (!weekend(dayIndex) || essential(job));
        if (!works) return leisure(sociability, hour);
        Shift sh = shiftOf(id, job);
        double rel = ((hour - sh.start()) % 24 + 24) % 24;
        double len = sh.length();
        if (rel >= 23) return Activity.COMMUTE_WORK;
        if (rel < len) return (len >= 8 && rel >= 4 && rel < 5) ? Activity.LUNCH : Activity.WORK;
        if (rel < len + 1) return Activity.COMMUTE_HOME;
        if (rel >= 15) return Activity.SLEEP;
        double freeEnd = 14;
        if (freeEnd - (len + 1) <= 1) return Activity.HOME;
        if (rel < len + 2) return Activity.SHOP;
        if (rel < freeEnd) return sociability >= 50 ? Activity.SOCIAL : Activity.RECREATE;
        return Activity.HOME;
    }

    private static Activity leisure(int sociability, double h) {
        if (h >= 23 || h < 7) return Activity.SLEEP;
        if (h < 9) return Activity.HOME;
        if (h < 12) return Activity.RECREATE;
        if (h < 13) return Activity.LUNCH;
        if (h < 16) return sociability < 50 ? Activity.SHOP : Activity.SOCIAL;
        if (h < 19) return sociability >= 40 ? Activity.SOCIAL : Activity.RECREATE;
        return Activity.HOME;
    }
}
