package com.lifecity.core;

import static org.junit.jupiter.api.Assertions.*;

import com.lifecity.core.job.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class JobsTest {
    private static final List<String> REQUIRED = List.of("police_officer", "detective", "doctor", "nurse", "paramedic", "firefighter", "mechanic", "taxi_driver", "bus_driver",
        "truck_driver", "delivery_worker", "construction_worker", "security_guard", "cashier", "shop_manager", "restaurant_worker", "chef", "farmer", "miner", "factory_worker",
        "office_employee", "programmer", "teacher", "pilot", "business_owner");

    @Test void all25CareersExist() {
        assertEquals(25, Jobs.all().size());
        for (String id : REQUIRED) assertNotNull(Jobs.get(id), id);
    }
    @Test void everyCareerHasGameplayExceptOwner() {
        for (JobDef j : Jobs.all()) {
            if (j.id.equals("business_owner")) continue;
            assertFalse(j.tasks.isEmpty(), j.id + " has no tasks");
            assertTrue(j.shiftWage > 0, j.id);
            assertEquals(4, j.rankTitles.length);
            for (TaskTemplate t : j.tasks) { assertTrue(t.min() >= 1 && t.max() >= t.min(), j.id); if (t.kind() == TaskKind.MINIGAME) assertTrue(QuizBank.hasTopic(t.target()), j.id + " topic " + t.target()); }
        }
    }
    private static final class Q implements Qualifier {
        int rep; Education edu = Education.NONE; Set<License> lic = EnumSet.noneOf(License.class); int skill;
        public int reputation() { return rep; } public Education education() { return edu; }
        public boolean hasLicense(License l) { return lic.contains(l); } public int skillLevel(Skill s) { return skill; }
    }
    @Test void requirementsAreReported() {
        Q q = new Q();
        List<String> miss = Jobs.get("doctor").unmet(q);
        assertFalse(miss.isEmpty());
        q.rep = 50; q.edu = Education.MASTER; q.lic.add(License.MEDICAL); q.skill = 50;
        assertTrue(Jobs.get("doctor").unmet(q).isEmpty());
        assertTrue(Jobs.get("cashier").unmet(new Q()).isEmpty());
    }
    @Test void shiftPaysMoreWhenCompletedAndRanksUp() {
        JobDef j = Jobs.get("cashier"); Employment e = new Employment(); e.hire(j.id, UUID.randomUUID(), null, 0);
        Shift s = ShiftEngine.start(j, e, new Random(1), 0, 12000, null);
        long none = ShiftEngine.grossPay(j, e, s, 1.0);
        for (Task t : s.tasks) t.progress = t.goal;
        long full = ShiftEngine.grossPay(j, e, s, 1.0);
        assertTrue(full > none);
        assertTrue(s.complete());
        e.xp = 100000; e.performance = 80;
        assertEquals(ShiftEngine.Outcome.PROMOTED, ShiftEngine.finish(e, s, 1));
        assertEquals(1, e.rank);
    }
    @Test void poorPerformanceLeadsToWarningsThenTermination() {
        JobDef j = Jobs.get("cashier"); Employment e = new Employment(); e.hire(j.id, UUID.randomUUID(), null, 0);
        ShiftEngine.Outcome last = ShiftEngine.Outcome.OK; int shifts = 0;
        while (last != ShiftEngine.Outcome.FIRED && shifts++ < 100) {
            Shift s = ShiftEngine.start(j, e, new Random(shifts), 0, 12000, null);
            last = ShiftEngine.finish(e, s, shifts); // nothing done
        }
        assertEquals(ShiftEngine.Outcome.FIRED, last);
        assertEquals(3, e.warnings);
        e.end(10, true);
        assertFalse(e.employed());
        assertEquals(40, ShiftEngine.benefit(e, 11));
        assertEquals(0, ShiftEngine.benefit(e, 30));
    }
    @Test void taxIsProgressive() {
        assertEquals(0, Tax.income(0));
        assertEquals(24, Tax.income(300));
        assertTrue(Tax.income(1000) > Tax.income(500) * 2 - 50);
        assertTrue((double) Tax.income(2000) / 2000 > (double) Tax.income(200) / 200);
    }
    @Test void quizAnswersAreValidAndArithmeticCorrect() {
        Random r = new Random(5);
        for (int i = 0; i < 200; i++) {
            Question q = QuizBank.arithmetic(r);
            assertTrue(q.correct() >= 0 && q.correct() < 4);
            String p = q.prompt().replace("Invoice check: ", "").replace(" = ?", "");
            String[] parts = p.split(" x | \\+ ");
            int exp = Integer.parseInt(parts[0]) * Integer.parseInt(parts[1]) + Integer.parseInt(parts[2]);
            assertEquals(String.valueOf(exp), q.options()[q.correct()]);
            assertEquals(4, new HashSet<>(Arrays.asList(q.options())).size());
        }
    }
}
