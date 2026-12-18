package com.lifecity.core.sim;

import com.lifecity.core.bank.Ledger;
import com.lifecity.core.bank.Result;
import com.lifecity.core.bank.TxType;
import com.lifecity.core.biz.BizOps;
import com.lifecity.core.biz.Business;
import com.lifecity.core.job.JobDef;
import com.lifecity.core.job.Rank;
import com.lifecity.core.job.Tax;
import com.lifecity.core.market.Catalog;
import com.lifecity.core.market.Commodity;
import com.lifecity.core.market.Market;
import com.lifecity.core.needs.Needs;
import com.lifecity.core.poi.Poi;
import com.lifecity.core.poi.PoiType;
import java.util.Random;
import java.util.UUID;

/**
 * Abstract (off-screen) simulation of one citizen. It is cheap and Minecraft-free: when nobody is nearby a citizen still
 * works, earns, eats, shops and moves between places, so the city keeps functioning.
 */
public final class CitizenSim {
    /** Everything the simulation needs from the world. */
    public interface Env {
        Ledger ledger();
        Market market();
        long tick();
        long day();
        int hour();
        Poi poi(UUID id);
        Poi nearest(PoiType type, String dim, double x, double y, double z);
        Business businessAtPoi(UUID poiId);
        double needsRate();
        int salesTaxPct();
    }
    private CitizenSim() {}

    public static void step(CitizenRecord c, Env env, Random rnd, double hours) {
        if (c.status != CitizenRecord.Status.OK) {
            if (env.tick() >= c.statusUntil) c.status = CitizenRecord.Status.OK; else { c.needs.tick(hours, env.needsRate(), Needs.Rates.DEFAULT, true, false); return; }
        }
        JobDef job = c.job.job();
        double hourF = Schedule.hourF(env.tick());
        long dayIndex = env.tick() / 24000L;
        Activity next = Schedule.at(c.id, job, c.personality.sociability, dayIndex, hourF);

        if (c.activity == Activity.WORK && next != Activity.WORK && next != Activity.LUNCH) payShift(c, job, env, rnd);

        c.activity = next;
        Poi target = targetFor(c, next, env);
        if (target != null) { c.dim = target.dim; c.x = target.x + 0.5; c.y = target.y; c.z = target.z + 0.5; c.placed = true; }

        c.needs.tick(hours, env.needsRate(), Needs.Rates.DEFAULT, next == Activity.SLEEP, next == Activity.WORK);
        if (next != Activity.SLEEP && next != Activity.WORK && next != Activity.COMMUTE_WORK) {
            if (c.needs.food < 45) eat(c, env, rnd);
            if (c.needs.water < 45) drink(c, env, rnd);
        }
        if (next == Activity.HOME && c.needs.hygiene < 35) c.needs.wash(60);
        if (next == Activity.RECREATE || next == Activity.SOCIAL) c.needs.relax(8 * hours);
        double comfort = (c.needs.food + c.needs.water + c.needs.energy + c.needs.hygiene) / 4.0 - c.needs.stress * 0.4;
        c.mood = (int) Math.max(0, Math.min(100, Math.round(c.mood * 0.7 + comfort * 0.3)));
        c.lastSimTick = env.tick();
    }

    public static Poi targetFor(CitizenRecord c, Activity a, Env env) {
        Poi home = c.home == null ? null : env.poi(c.home);
        Poi work = c.job.workplace == null ? null : env.poi(c.job.workplace);
        switch (a) {
            case SLEEP: case HOME: return home;
            case COMMUTE_WORK: case WORK: return work != null ? work : home;
            case COMMUTE_HOME: return home;
            case LUNCH: { Poi p = env.nearest(PoiType.RESTAURANT, c.dim, c.x, c.y, c.z); return p != null ? p : work; }
            case SHOP: { Poi p = env.nearest(c.personality.thrift > 50 ? PoiType.SUPERMARKET : PoiType.MALL, c.dim, c.x, c.y, c.z); if (p == null) p = env.nearest(PoiType.CONVENIENCE, c.dim, c.x, c.y, c.z); return p != null ? p : home; }
            case SOCIAL: { Poi p = env.nearest(PoiType.PARK, c.dim, c.x, c.y, c.z); if (p == null) p = env.nearest(PoiType.RESTAURANT, c.dim, c.x, c.y, c.z); return p != null ? p : home; }
            case RECREATE: { Poi p = env.nearest(PoiType.PARK, c.dim, c.x, c.y, c.z); return p != null ? p : home; }
            default: return home;
        }
    }

    private static void payShift(CitizenRecord c, JobDef job, Env env, Random rnd) {
        if (job == null || c.lastShiftPaidDay == env.day()) return;
        c.lastShiftPaidDay = env.day();
        double mult = env.market().wageMultiplier();
        long gross = Math.round(job.shiftWage * Rank.WAGE_MULT[Math.max(0, Math.min(3, c.job.rank))] * mult);
        if (gross <= 0) return;
        Ledger l = env.ledger();
        Business b = c.job.workplace == null ? null : env.businessAtPoi(c.job.workplace);
        UUID payer = (b != null && !b.cityRun()) ? b.id : Ledger.TREASURY;
        Result r = l.transfer(payer, c.id, gross, TxType.WAGE, "Wage " + job.title, env.tick(), null);
        if (!r.ok()) {
            if (++c.unpaidWageDays >= 3) { c.job.end(env.day(), false); c.unpaidWageDays = 0; if (b != null) b.staff.remove(c.id); }
            return;
        }
        c.unpaidWageDays = 0;
        if (b != null && payer.equals(b.id)) b.expensesToday += gross;
        long tax = Tax.income(gross);
        if (tax > 0) l.transfer(c.id, Ledger.TREASURY, tax, TxType.TAX, "Income tax", env.tick(), null);
        c.job.shifts++; c.job.xp += 20;
        if (c.job.rank < 3 && c.job.xp >= Rank.XP[c.job.rank + 1]) c.job.rank++;
    }

    private static void eat(CitizenRecord c, Env env, Random rnd) {
        if (buy(c, env, rnd, Commodity.MEAL, Commodity.FOOD)) { c.needs.eat(38); return; }
        // cook at home from groceries
        if (c.home != null && env.ledger().transfer(c.id, Ledger.TREASURY, 6, TxType.PURCHASE, "Groceries", env.tick(), null).ok()) c.needs.eat(30);
    }
    private static void drink(CitizenRecord c, Env env, Random rnd) {
        if (buy(c, env, rnd, Commodity.DRINK, Commodity.DRINK)) { c.needs.drink(40); return; }
        if (c.home != null) c.needs.drink(35); // tap water
    }

    private static boolean buy(CitizenRecord c, Env env, Random rnd, Commodity a, Commodity b2) {
        PoiType[] types = {PoiType.RESTAURANT, PoiType.SUPERMARKET, PoiType.CONVENIENCE};
        for (PoiType t : types) {
            Poi p = env.nearest(t, c.dim, c.x, c.y, c.z);
            if (p == null || p.dist2((int) c.x, (int) c.y, (int) c.z) > 160.0 * 160.0) continue;
            Business biz = env.businessAtPoi(p.id);
            if (biz == null) continue;
            for (var e : biz.stock.entrySet()) {
                Catalog.Entry ce = Catalog.get(e.getKey());
                if (ce == null || (ce.commodity() != a && ce.commodity() != b2) || e.getValue() <= 0) continue;
                BizOps.Sale s = BizOps.sell(env.ledger(), env.market(), biz, ce.key(), 1, c.id, null, env.hour(), env.salesTaxPct(), env.tick());
                if (s.ok()) return true;
            }
        }
        return false;
    }
}
