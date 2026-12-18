package com.lifecity.core.market;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/** Supply-and-demand price model. Purchases raise demand, restocking raises supply, both decay towards a baseline each day. */
public final class Market {
    public static final class Stock { public double supply = 100, demand = 100; }
    public static final double BASELINE = 100;

    public final Map<Commodity, Stock> stock = new EnumMap<>(Commodity.class);
    public double inflation = 1.0;
    public EconomyEvent event = EconomyEvent.NONE;
    public int eventDaysLeft;
    public long day;

    public Market() { for (Commodity c : Commodity.values()) stock.put(c, new Stock()); }

    public long price(Commodity c) {
        Stock s = stock.get(c);
        double ratio = (s.demand + 20) / (s.supply + 20);
        double factor = Math.max(0.6, Math.min(2.2, Math.pow(ratio, 0.4)));
        return Math.max(1, Math.round(c.base * factor * inflation * event.commodityMult(c)));
    }
    /** Cost a business pays its supplier for one unit. */
    public long wholesale(Commodity c) { return Math.max(1, Math.round(price(c) * 0.55)); }

    public void recordSale(Commodity c, int qty) {
        Stock s = stock.get(c);
        s.demand = Math.min(10 * BASELINE, s.demand + qty);
        s.supply = Math.max(0, s.supply - qty * 0.5);
    }
    public void recordSupply(Commodity c, int qty) { Stock s = stock.get(c); s.supply = Math.min(10 * BASELINE, s.supply + qty); }

    public double wageMultiplier() { return event.wageMult; }

    /** Advance one game day. Deterministic for a given Random. */
    public void dailyUpdate(Random rng) {
        day++;
        for (Stock s : stock.values()) {
            s.demand = BASELINE + (s.demand - BASELINE) * 0.7 + rng.nextGaussian() * 1.5;
            s.supply = BASELINE + (s.supply - BASELINE) * 0.8 + rng.nextGaussian() * 1.5;
            s.demand = Math.max(0, s.demand); s.supply = Math.max(0, s.supply);
        }
        inflation = Math.max(0.5, Math.min(3.0, inflation * (1 + event.inflationDrift + rng.nextGaussian() * 0.0001)));
        if (event != EconomyEvent.NONE) {
            if (--eventDaysLeft <= 0) { event = EconomyEvent.NONE; eventDaysLeft = 0; }
        } else if (rng.nextDouble() < 0.06) {
            EconomyEvent[] all = EconomyEvent.values();
            event = all[1 + rng.nextInt(all.length - 1)];
            eventDaysLeft = 3 + rng.nextInt(6);
        }
    }
}
