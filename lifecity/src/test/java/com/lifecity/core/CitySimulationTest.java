package com.lifecity.core;

import static org.junit.jupiter.api.Assertions.*;

import com.lifecity.core.bank.*;
import com.lifecity.core.biz.*;
import com.lifecity.core.market.Market;
import com.lifecity.core.poi.*;
import com.lifecity.core.prop.*;
import com.lifecity.core.sim.*;
import com.lifecity.core.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CitySimulationTest {
    private static final String DIM = "minecraft:overworld";

    private World city(Random r) {
        World w = new World();
        for (int i = 0; i < 12; i++) Seeder.addPoi(w, i % 3 == 0 ? PoiType.APARTMENT : PoiType.HOME, "Home " + i, DIM, i * 20, 64, 0, 6);
        Seeder.addPoi(w, PoiType.SUPERMARKET, "Market", DIM, 0, 64, 50, 10);
        Seeder.addPoi(w, PoiType.CONVENIENCE, "Corner", DIM, 30, 64, 50, 10);
        Seeder.addPoi(w, PoiType.RESTAURANT, "Diner", DIM, 60, 64, 50, 10);
        Seeder.addPoi(w, PoiType.POLICE_STATION, "Station", DIM, 90, 64, 50, 10);
        Seeder.addPoi(w, PoiType.HOSPITAL, "Hospital", DIM, 120, 64, 50, 10);
        Seeder.addPoi(w, PoiType.FIRE_STATION, "Fire", DIM, 150, 64, 50, 10);
        Seeder.addPoi(w, PoiType.SCHOOL, "School", DIM, 180, 64, 50, 10);
        Seeder.addPoi(w, PoiType.PARK, "Park", DIM, 100, 64, 100, 20);
        Seeder.populate(w, r, 30);
        return w;
    }

    private CitizenSim.Env env(World w, long[] tick) {
        return new CitizenSim.Env() {
            public Ledger ledger() { return w.ledger; } public Market market() { return w.market; }
            public long tick() { return tick[0]; } public long day() { return tick[0] / 24000L; }
            public int hour() { return Schedule.hour(tick[0]); }
            public Poi poi(UUID id) { return w.pois.get(id); }
            public Poi nearest(PoiType t, String d, double x, double y, double z) { return w.nearest(t, d, x, y, z); }
            public Business businessAtPoi(UUID id) { return w.businessAtPoi(id); }
            public double needsRate() { return 1.0; } public int salesTaxPct() { return 5; }
        };
    }

    @Test void identitiesAreUnique() {
        World w = city(new Random(1));
        assertEquals(30, w.citizens.size());
        Set<String> names = new HashSet<>(); for (CitizenRecord c : w.citizens.values()) assertTrue(names.add(c.name), "duplicate name " + c.name);
        Set<UUID> homes = new HashSet<>(); for (CitizenRecord c : w.citizens.values()) assertTrue(c.home == null || homes.add(c.home), "shared home");
    }

    @Test void cityRunsForSixtyDaysWithoutBreakingEconomy() {
        Random r = new Random(7); World w = city(r); long[] tick = {0};
        var env = env(w, tick);
        long cashMintedBefore = w.ledger.cashMinted();
        Hiring.fillVacancies(w, r, 0);
        assertTrue(w.employedCitizens() > 0, "citizens should be hired");
        long steps = 60L * 24;
        for (long s = 0; s < steps; s++) {
            tick[0] = s * 1000L;
            for (CitizenRecord c : w.citizens.values()) CitizenSim.step(c, env, r, 1.0);
            if (s % 24 == 23) DailyCycle.run(w, tick[0] / 24000L, tick[0], r);
        }
        for (CitizenRecord c : w.citizens.values()) {
            assertTrue(w.ledger.balance(c.id) >= 0, c.name + " went negative");
            assertTrue(c.needs.food >= 0 && c.needs.food <= 100);
            assertTrue(c.placed);
        }
        for (Business b : w.businesses.values()) assertTrue(w.ledger.balance(b.id) >= 0, b.name + " negative");
        assertEquals(w.ledger.cashMinted() - w.ledger.cashBurned(), w.ledger.sumBalances(), "conservation (no wallets here)");
        assertEquals(cashMintedBefore, w.ledger.cashMinted());
        assertTrue(w.unemployment() < 0.9);
        long shops = 0; for (Business b : w.businesses.values()) shops += b.lifetimeRevenue;
        assertTrue(shops > 0, "citizens should spend money in shops");
        double avgFood = w.citizens.values().stream().mapToDouble(c -> c.needs.food).average().orElse(0);
        assertTrue(avgFood > 20, "citizens should be able to feed themselves, avg food " + avgFood);
    }

    @Test void routinesFollowWorkSchedule() {
        Random r = new Random(3); World w = city(r);
        Hiring.fillVacancies(w, r, 0);
        CitizenRecord worker = w.citizens.values().stream().filter(c -> c.job.employed() && c.job.job().site == PoiType.SUPERMARKET).findFirst().orElse(null);
        assertNotNull(worker);
        var js = worker.job.job();
        var sh = Schedule.shiftOf(worker.id, js);
        assertEquals(Activity.WORK, Schedule.at(worker.id, js, 50, 1, sh.start() + 1));
        assertEquals(Activity.SLEEP, Schedule.at(worker.id, js, 50, 1, (sh.start() + 18) % 24));
        assertEquals(Activity.COMMUTE_WORK, Schedule.at(worker.id, js, 50, 1, (sh.start() + 23.5) % 24));
    }

    @Test void businessSalesAreValidatedAndTaxed() {
        Random r = new Random(2); World w = city(r);
        Business shop = w.businesses.values().stream().filter(b -> b.type == BizType.SUPERMARKET).findFirst().get();
        BizOps.autoRestock(w.ledger, w.market, shop, 0);
        UUID buyer = UUID.randomUUID(); w.ledger.open(buyer, AccountType.PERSONAL, "b"); w.ledger.mintToAccount(buyer, 500, TxType.ADJUST, "", 0);
        long treasury = w.ledger.balance(Ledger.TREASURY);
        var ok = BizOps.sell(w.ledger, w.market, shop, "bread", 3, buyer, null, 12, 5, 1);
        assertTrue(ok.ok(), ok.message());
        assertEquals(500 - ok.total(), w.ledger.balance(buyer));
        assertTrue(w.ledger.balance(Ledger.TREASURY) > treasury - 1, "sales tax paid");
        assertFalse(BizOps.sell(w.ledger, w.market, shop, "bread", 0, buyer, null, 12, 5, 1).ok());
        assertFalse(BizOps.sell(w.ledger, w.market, shop, "bread", 1, buyer, null, 3, 5, 1).ok(), "closed at 3am");
        assertFalse(BizOps.sell(w.ledger, w.market, shop, "medkit_not_real", 1, buyer, null, 12, 5, 1).ok());
        assertFalse(BizOps.sell(w.ledger, w.market, shop, "bread", 64, UUID.randomUUID(), null, 12, 5, 1).ok(), "no account");
    }

    @Test void propertyRentEvictionAndAccess() {
        World w = new World(); Poi p = Seeder.addPoi(w, PoiType.HOME, "H", DIM, 0, 64, 0, 6);
        Property pr = w.properties.get(p.link);
        UUID t = UUID.randomUUID(), other = UUID.randomUUID();
        w.ledger.open(t, AccountType.PERSONAL, "t"); w.ledger.mintToAccount(t, 200, TxType.ADJUST, "", 0);
        assertTrue(PropOps.rent(w.ledger, pr, t, 0).ok());
        assertTrue(pr.canAccess(t)); assertFalse(pr.canAccess(other));
        pr.keys.add(other); assertTrue(pr.canAccess(other));
        w.ledger.transfer(t, Ledger.TREASURY, w.ledger.balance(t), TxType.TRANSFER, "", 0, null);
        String ev = null;
        for (int d = 0; d < 4 && !"evicted".equals(ev); d++) ev = PropOps.dailyBilling(w.ledger, pr, d);
        assertEquals("evicted", ev);
        assertNull(pr.tenant); assertFalse(pr.canAccess(other), "keys revoked");
    }

    @Test void playerBusinessLifecycle() {
        World w = new World(); Poi p = Seeder.addPoi(w, PoiType.CONVENIENCE, "Shop", DIM, 0, 64, 0, 6);
        Business b = w.businesses.get(p.link);
        UUID me = UUID.randomUUID(); w.ledger.open(me, AccountType.PERSONAL, "me");
        assertFalse(BizOps.purchase(w.ledger, b, me, 0).ok(), "cannot afford");
        w.ledger.mintToAccount(me, b.salePrice() + 100, TxType.ADJUST, "", 0);
        assertTrue(BizOps.purchase(w.ledger, b, me, 0).ok());
        assertEquals(me, b.owner);
        assertFalse(BizOps.purchase(w.ledger, b, me, 0).ok(), "already owned");
        w.ledger.transfer(me, b.id, 100, TxType.TRANSFER, "", 0, null);
        assertTrue(BizOps.restock(w.ledger, w.market, b, "bread", 10, 0).ok());
        assertEquals(10, b.stock.get("bread"));
        assertFalse(BizOps.restock(w.ledger, w.market, b, "tee_red", 10, 0).ok(), "not a product of this type");
        assertFalse(BizOps.restock(w.ledger, w.market, b, "bread", 9999, 0).ok());
        // unpaid upkeep eventually repossesses
        w.ledger.transfer(b.id, me, w.ledger.balance(b.id), TxType.TRANSFER, "", 0, null);
        boolean repo = false; for (int d = 0; d < 8; d++) repo |= BizOps.dailyClose(w.ledger, b, d, d);
        assertTrue(repo); assertNull(b.owner);
    }
}
