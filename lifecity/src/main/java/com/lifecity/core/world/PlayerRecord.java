package com.lifecity.core.world;

import com.lifecity.core.bank.Wallet;
import com.lifecity.core.health.Injury;
import com.lifecity.core.job.Education;
import com.lifecity.core.job.Employment;
import com.lifecity.core.job.License;
import com.lifecity.core.job.Qualifier;
import com.lifecity.core.job.Shift;
import com.lifecity.core.job.Skill;
import com.lifecity.core.needs.Needs;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Persistent state of one player. The account id equals the player's UUID. */
public final class PlayerRecord implements Qualifier {
    public record Message(UUID from, String fromName, String text, long tick, boolean read) {}
    public record Waypoint(String label, String dim, int x, int y, int z) {}

    public UUID id;
    public String name = "";
    public final Wallet wallet = new Wallet();
    public final Needs needs = new Needs();
    public final Employment job = new Employment();
    public Shift shift;
    public int reputation;
    public Education education = Education.NONE;
    public final Set<License> licenses = EnumSet.noneOf(License.class);
    public final int[] skillXp = new int[Skill.values().length];
    public final List<Injury> injuries = new ArrayList<>();
    public long lastDailyDay = -1, lastNeedsTick;
    public long applyBlockedUntilTick;
    public int priors;
    public long jailUntilTick;
    public boolean jailed;
    public final List<Long> openCharges = new ArrayList<>();
    public final Set<UUID> contacts = new LinkedHashSet<>();
    public final List<Message> messages = new ArrayList<>();
    public Waypoint waypoint;
    public final Set<UUID> vehicles = new LinkedHashSet<>();
    public boolean introSeen;

    // --- Qualifier ---
    @Override public int reputation() { return reputation; }
    @Override public Education education() { return education; }
    @Override public boolean hasLicense(License l) { return licenses.contains(l); }
    @Override public int skillLevel(Skill s) { return Skill.levelForXp(skillXp[s.ordinal()]); }

    public int addSkillXp(Skill s, int xp) {
        int before = skillLevel(s);
        skillXp[s.ordinal()] = Math.min(Skill.xpForLevel(100), skillXp[s.ordinal()] + Math.max(0, xp));
        return skillLevel(s) - before;
    }
    public void addMessage(UUID from, String name, String text, long tick) {
        messages.add(0, new Message(from, name, text.length() > 200 ? text.substring(0, 200) : text, tick, false));
        while (messages.size() > 50) messages.remove(messages.size() - 1);
    }
    public void changeReputation(int delta) { reputation = Math.max(-100, Math.min(1000, reputation + delta)); }
}
