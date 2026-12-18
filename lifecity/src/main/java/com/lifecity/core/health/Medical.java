package com.lifecity.core.health;

import java.util.List;

/** Medical rules shared by players and citizens. */
public final class Medical {
    private Medical() {}
    public static InjuryType fromFall(double distance) { return distance >= 6 ? InjuryType.FRACTURE : InjuryType.BRUISE; }
    public static int severityFromDamage(float damage) { return damage >= 12 ? 3 : damage >= 6 ? 2 : 1; }

    /** Can a bandage treat this? Bandages stop bleeding and soothe bruises/burns; fractures and illness need a medkit or a hospital. */
    public static boolean bandageTreats(InjuryType t) { return t == InjuryType.BLEEDING || t == InjuryType.BRUISE || t == InjuryType.BURN; }
    public static boolean medkitTreats(InjuryType t, int severity) { return t != InjuryType.ILLNESS || severity <= 2; }

    public static long hospitalBill(List<Injury> injuries, boolean ambulance) {
        long bill = ambulance ? 150 : 50;
        for (Injury i : injuries) bill += 60L * i.severity * (i.type == InjuryType.FRACTURE ? 2 : 1);
        return bill;
    }
    /** Health damage per game minute from untreated bleeding (hearts*2 units); never lethal on its own. */
    public static float bleedPerMinute(int severity) { return 0.5f * severity; }
    public static float speedPenalty(List<Injury> injuries) {
        float p = 0; for (Injury i : injuries) if (i.type == InjuryType.FRACTURE) p += 0.12f * i.severity; return Math.min(0.5f, p);
    }
}
