package com.lifecity.core.sim;

import java.util.UUID;

/** Context-aware lines. They depend on needs, schedule, personality, relationship and remembered events. */
public final class Dialogue {
    private Dialogue() {}

    public static String greeting(CitizenRecord c, UUID player, int hour) {
        int aff = c.affinityWith(player);
        var robbed = c.recent("robbed", player);
        var assaulted = c.recent("assaulted", player);
        var helped = c.recent("helped", player);
        if (assaulted != null) return "Stay away from me! I remember what you did.";
        if (robbed != null) return "You... you're the one who robbed me. Please leave.";
        if (c.needs.food < 20) return "Sorry, I haven't eaten all day. I can barely think.";
        if (c.needs.energy < 15) return "I'm exhausted... what do you want?";
        if (helped != null && aff > 10) return "Hey, thanks again for the help earlier. I owe you one.";
        String tod = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        if (aff >= 40) return tod + ", friend! Great to see you again.";
        if (aff <= -30) return "What do you want?";
        if (c.personality.sociability > 65) return tod + "! I'm " + c.name + ". Lovely to meet you!";
        return tod + ". I'm " + c.name + ".";
    }

    public static String aboutWork(CitizenRecord c) {
        if (!c.job.employed()) return "I'm between jobs at the moment. If you hear of an opening, let me know.";
        return "I work as a " + c.job.job().title.toLowerCase() + " (" + c.job.rankTitle() + "). " + (c.mood > 60 ? "I like it, mostly." : "It's been a rough stretch, honestly.");
    }

    public static String rumour(CitizenRecord c, double heat, int hour) {
        if (heat > 6) return "People say the police are looking for someone around here. Be careful.";
        if (c.needs.stress > 60) return "Everything feels expensive lately, and everyone's on edge.";
        return hour < 12 ? "Quiet morning. The shops should be opening soon." : "Nothing much new in town today.";
    }

    public static String thanksForGift(CitizenRecord c) { return c.personality.sociability > 50 ? "Oh, that's so kind of you! Thank you!" : "Oh. Thank you. That's... nice."; }
}
