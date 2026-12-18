package com.lifecity.core;

import static org.junit.jupiter.api.Assertions.*;

import com.lifecity.core.market.*;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MarketTest {
    @Test void demandRaisesPriceAndSupplyLowersIt() {
        Market m = new Market();
        long base = m.price(Commodity.FOOD);
        m.recordSale(Commodity.FOOD, 400);
        long high = m.price(Commodity.FOOD);
        assertTrue(high > base);
        m.recordSupply(Commodity.FOOD, 900);
        assertTrue(m.price(Commodity.FOOD) < high);
    }
    @Test void priceIsBoundedAndPositive() {
        Market m = new Market();
        for (int i = 0; i < 100; i++) m.recordSale(Commodity.FUEL, 500);
        assertTrue(m.price(Commodity.FUEL) <= Commodity.FUEL.base * 2.2 * 3.0 * 2.2 + 1);
        Market n = new Market(); for (int i = 0; i < 100; i++) n.recordSupply(Commodity.FUEL, 500);
        assertTrue(n.price(Commodity.FUEL) >= 1);
    }
    @Test void pricesRevertTowardsBaselineOverDays() {
        Market m = new Market(); Random r = new Random(1);
        m.recordSale(Commodity.MEAL, 800);
        long spike = m.price(Commodity.MEAL);
        for (int i = 0; i < 30; i++) m.dailyUpdate(r);
        assertTrue(m.price(Commodity.MEAL) < spike);
    }
    @Test void dailyUpdateIsDeterministicForSeed() {
        Market a = new Market(), b = new Market(); Random r1 = new Random(9), r2 = new Random(9);
        for (int i = 0; i < 60; i++) { a.dailyUpdate(r1); b.dailyUpdate(r2); }
        for (Commodity c : Commodity.values()) assertEquals(a.price(c), b.price(c));
    }
    @Test void foodShortageRaisesFoodOnly() {
        Market m = new Market(); long food = m.price(Commodity.FOOD), fuel = m.price(Commodity.FUEL);
        m.event = EconomyEvent.FOOD_SHORTAGE; m.eventDaysLeft = 3;
        assertTrue(m.price(Commodity.FOOD) > food); assertEquals(fuel, m.price(Commodity.FUEL));
    }
    @Test void catalogPricesComeFromMarket() {
        Market m = new Market();
        for (var e : Catalog.all().values()) assertTrue(e.price(m) >= 1 && e.wholesale(m) <= e.price(m), e.key());
    }
}
