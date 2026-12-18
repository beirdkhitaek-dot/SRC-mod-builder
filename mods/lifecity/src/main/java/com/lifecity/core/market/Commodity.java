package com.lifecity.core.market;

/** Trade categories with a base unit price. Real prices come from {@link Market}. */
public enum Commodity {
    FOOD(8), MEAL(18), DRINK(5), GROCERIES(25), FUEL(4), CLOTHING(45), ELECTRONICS(160),
    MEDICINE(30), MATERIALS(12), PARTS(40), VEHICLE(9000), SERVICE(25);
    public final long base;
    Commodity(long base) { this.base = base; }
}
