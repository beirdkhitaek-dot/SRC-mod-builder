package com.lifecity.core.world;

import com.lifecity.core.biz.BizType;
import com.lifecity.core.biz.Business;
import com.lifecity.core.job.JobDef;
import com.lifecity.core.job.Jobs;
import com.lifecity.core.poi.Poi;
import com.lifecity.core.poi.PoiType;
import com.lifecity.core.sim.CitizenRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Matches unemployed citizens with vacancies at businesses and public buildings. */
public final class Hiring {
    private Hiring() {}

    /** Jobs a building of this kind hires citizens for. */
    public static List<JobDef> jobsFor(PoiType t) {
        List<JobDef> out = new ArrayList<>();
        for (JobDef j : Jobs.all()) if (j.site == t && !j.id.equals("business_owner")) out.add(j);
        return out;
    }

    public static int slots(World w, Poi p) {
        Business b = w.businessAtPoi(p.id);
        if (b != null) return b.jobSlots();
        return switch (p.type) { case POLICE_STATION, FIRE_STATION, SCHOOL, HOSPITAL -> 6; case HOME, APARTMENT, ATM, BUS_STOP, PARK -> 0; default -> 3; };
    }
    public static int filled(World w, UUID poiId) { int n = 0; for (CitizenRecord c : w.citizens.values()) if (poiId.equals(c.job.workplace) && c.job.employed()) n++; return n; }

    /** One pass: every unemployed working-age citizen tries to take a vacancy. Returns the number hired. */
    public static int fillVacancies(World w, Random rnd, long tick) {
        List<Poi> workplaces = new ArrayList<>();
        for (Poi p : w.pois.values()) if (slots(w, p) > 0 && !jobsFor(p.type).isEmpty()) workplaces.add(p);
        if (workplaces.isEmpty()) return 0;
        int hired = 0;
        List<CitizenRecord> jobless = new ArrayList<>();
        for (CitizenRecord c : w.citizens.values()) if (!c.job.employed() && c.age >= 18 && c.age < 65 && c.job.blockedUntilDay <= w.lastDay) jobless.add(c);
        java.util.Collections.shuffle(jobless, rnd);
        for (CitizenRecord c : jobless) {
            java.util.Collections.shuffle(workplaces, rnd);
            for (Poi p : workplaces) {
                if (filled(w, p.id) >= slots(w, p)) continue;
                Business b = w.businessAtPoi(p.id);
                if (b != null && !b.cityRun() && w.ledger.balance(b.id) < 500) continue; // player businesses must be able to pay
                List<JobDef> js = jobsFor(p.type);
                JobDef j = js.get(rnd.nextInt(js.size()));
                c.job.hire(j.id, b != null && !b.cityRun() ? b.id : com.lifecity.core.bank.Ledger.TREASURY, p.id, tick);
                if (b != null) b.staff.put(c.id, j.id);
                hired++; break;
            }
        }
        return hired;
    }
}
