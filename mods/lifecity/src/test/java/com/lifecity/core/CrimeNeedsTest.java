package com.lifecity.core;

import static org.junit.jupiter.api.Assertions.*;

import com.lifecity.core.crime.*;
import com.lifecity.core.needs.Needs;
import java.util.*;
import org.junit.jupiter.api.Test;

class CrimeNeedsTest {
    @Test void wantedLevelsRiseWithHeatAndDecay() {
        assertEquals(0, Wanted.level(0)); assertEquals(1, Wanted.level(1)); assertEquals(5, Wanted.level(60));
        double h = 30; for (int i = 0; i < 200; i++) h = Wanted.decay(h, false);
        assertEquals(0, Wanted.level(h), "decays eventually");
        assertEquals(30, Wanted.decay(30, true));
    }
    @Test void witnessAccuracyFallsWithDistanceAndDarkness() {
        assertTrue(Witness.accuracy(5, false, false) > Witness.accuracy(30, false, false));
        assertTrue(Witness.accuracy(10, false, false) > Witness.accuracy(10, true, false));
        assertTrue(Witness.accuracy(10, false, true) > Witness.accuracy(10, false, false));
    }
    @Test void honestCitizensReportMoreOften() {
        Random r = new Random(3); int hi = 0, lo = 0;
        for (int i = 0; i < 2000; i++) { if (Witness.willReport(95, 50, 3, r)) hi++; if (Witness.willReport(5, 50, 3, r)) lo++; }
        assertTrue(hi > lo);
    }
    @Test void guiltyPleaIsLighterThanConviction() {
        CrimeEvent c = new CrimeEvent(); c.type = CrimeType.ROBBERY; c.evidence = 100;
        var plea = Justice.decide(List.of(c), 0, Justice.Plea.GUILTY, new Random(1));
        var trial = Justice.decide(List.of(c), 0, Justice.Plea.NOT_GUILTY, new Random(1));
        assertTrue(plea.guilty());
        if (trial.guilty()) assertTrue(plea.fine() < trial.fine() && plea.jailSeconds() < trial.jailSeconds());
        assertFalse(Justice.decide(List.of(), 0, Justice.Plea.GUILTY, new Random(1)).guilty());
    }
    @Test void priorsIncreaseFines() { assertTrue(Justice.fineFor(CrimeType.THEFT, 5) > Justice.fineFor(CrimeType.THEFT, 0)); }
    @Test void needsDecayAndRecover() {
        Needs n = new Needs(); n.tick(10, 1.0, Needs.Rates.DEFAULT, false, false);
        assertTrue(n.food < 85 && n.water < 85 && n.energy < 100);
        double e = n.energy; n.tick(5, 1.0, Needs.Rates.DEFAULT, true, false);
        assertTrue(n.energy > e);
        Needs off = new Needs(); off.tick(100, 0, Needs.Rates.DEFAULT, false, false);
        assertEquals(85, off.food);
        n.food = 0; n.water = 0; assertEquals(3, n.severity());
        n.eat(500); assertEquals(100, n.food);
    }
}
