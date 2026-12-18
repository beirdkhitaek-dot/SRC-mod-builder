package com.lifecity.core.world;

import com.lifecity.core.bank.Ledger;
import com.lifecity.core.bank.TxType;
import com.lifecity.core.biz.BizOps;
import com.lifecity.core.biz.Business;
import com.lifecity.core.job.ShiftEngine;
import com.lifecity.core.prop.PropOps;
import com.lifecity.core.prop.Property;
import com.lifecity.core.sim.CitizenRecord;
import java.util.ArrayList;
import java.util.Random;

/** Everything that happens once per game day, in a fixed order. Pure logic so a month can be simulated in a unit test. */
public final class DailyCycle {
    public record Summary(int repossessedBusinesses, int hired, int propertyEvents) {}
    private DailyCycle() {}

    public static Summary run(World w, long day, long tick, Random rnd) {
        w.lastDay = day;
        w.market.dailyUpdate(rnd);
        // loans, property, businesses
        w.loans.dailyCycle(w.ledger, tick);
        int propEvents = 0;
        for (Property p : w.properties.values()) if (PropOps.dailyBilling(w.ledger, p, tick) != null) propEvents++;
        int repo = 0;
        for (Business b : new ArrayList<>(w.businesses.values())) {
            BizOps.autoRestock(w.ledger, w.market, b, tick);
            if (BizOps.dailyClose(w.ledger, b, day, tick)) repo++;
        }
        // unemployment benefit for citizens
        for (CitizenRecord c : w.citizens.values()) {
            long ben = ShiftEngine.benefit(c.job, day);
            if (ben > 0) w.ledger.transfer(Ledger.TREASURY, c.id, ben, TxType.BENEFIT, "Unemployment benefit", tick, null);
        }
        int hired = Hiring.fillVacancies(w, rnd, tick);
        // citizens' housing: tenants pay through PropOps already; vacate if they lost the tenancy
        for (CitizenRecord c : w.citizens.values()) {
            if (c.home == null) continue;
            Property p = null; for (Property q : w.properties.values()) if (c.id.equals(q.tenant) || c.id.equals(q.owner)) { p = q; break; }
            if (p == null) c.home = null;
        }
        // heat decay
        for (var it = w.heat.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next(); Heat h = e.getValue();
            h.value = com.lifecity.core.crime.Wanted.decay(h.value, false);
            if (h.value < 0.5) it.remove();
        }
        return new Summary(repo, hired, propEvents);
    }
}
