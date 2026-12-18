package com.lifecity.core.market;

/** Macro events that shift prices, wages and hiring for a few days. */
public enum EconomyEvent {
    NONE("Stable economy", 1.00, 1.00, 0.000),
    BOOM("Economic boom", 1.08, 1.12, 0.0004),
    RECESSION("Recession", 0.92, 0.90, -0.0003),
    FOOD_SHORTAGE("Food shortage", 1.00, 1.00, 0.0002),
    FUEL_CRISIS("Fuel crisis", 1.00, 1.00, 0.0002),
    SUPPLY_GLUT("Supply glut", 1.00, 0.97, -0.0001);

    public final String label;
    public final double priceMult, wageMult, inflationDrift;
    EconomyEvent(String label, double priceMult, double wageMult, double inflationDrift) {
        this.label = label; this.priceMult = priceMult; this.wageMult = wageMult; this.inflationDrift = inflationDrift;
    }

    public double commodityMult(Commodity c) {
        double m = priceMult;
        if (this == FOOD_SHORTAGE && (c == Commodity.FOOD || c == Commodity.MEAL || c == Commodity.GROCERIES)) m *= 1.45;
        if (this == FUEL_CRISIS && c == Commodity.FUEL) m *= 2.2;
        return m;
    }
}
