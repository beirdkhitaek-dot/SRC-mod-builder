package com.lifecity.core.sim;

import com.lifecity.core.job.Employment;
import com.lifecity.core.needs.Needs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Everything about a citizen that must survive world restarts. The entity is only a puppet of this record. */
public final class CitizenRecord {
    public enum Status { OK, HOSPITAL, JAIL }
    public record Memory(long tick, String kind, UUID subject, int weight) {}

    public UUID id;
    public String name = "Citizen";
    public int age = 30, skin;
    public boolean female;
    public Personality personality = new Personality();
    public final Employment job = new Employment();
    public UUID home;
    public final Needs needs = new Needs();
    public int mood = 70, unpaidWageDays;
    public Status status = Status.OK;
    public long statusUntil;
    public Activity activity = Activity.HOME;
    public String dim = "minecraft:overworld";
    public double x, y, z;
    public boolean placed;
    public long lastSimTick, lastShiftPaidDay = -1;
    public final Map<UUID, Integer> affinity = new LinkedHashMap<>();
    public final List<Memory> memories = new ArrayList<>();
    /** Transient (not persisted): entity currently representing this citizen. */
    public transient UUID entity;

    public static final int MAX_MEMORIES = 12, MAX_RELATIONS = 24;

    public int affinityWith(UUID other) { return affinity.getOrDefault(other, 0); }
    public void adjustAffinity(UUID other, int delta) {
        int v = Math.max(-100, Math.min(100, affinityWith(other) + delta));
        affinity.put(other, v);
        while (affinity.size() > MAX_RELATIONS) {
            UUID weakest = null; int w = Integer.MAX_VALUE;
            for (var e : affinity.entrySet()) { int a = Math.abs(e.getValue()); if (a < w && !e.getKey().equals(other)) { w = a; weakest = e.getKey(); } }
            if (weakest == null) break; affinity.remove(weakest);
        }
    }
    public void remember(long tick, String kind, UUID subject, int weight) {
        memories.add(new Memory(tick, kind, subject, weight));
        while (memories.size() > MAX_MEMORIES) {
            int worst = 0;
            for (int i = 1; i < memories.size(); i++) if (memories.get(i).weight() < memories.get(worst).weight()) worst = i;
            memories.remove(worst);
        }
    }
    public Memory recent(String kind, UUID subject) {
        Memory best = null;
        for (Memory m : memories) if (m.kind().equals(kind) && (subject == null || subject.equals(m.subject())) && (best == null || m.tick() > best.tick())) best = m;
        return best;
    }
    public boolean isPolice() { return "police_officer".equals(job.jobId) || "detective".equals(job.jobId); }
    public String roleLabel() { return job.employed() ? job.job().title : (age >= 65 ? "retired" : "unemployed"); }
}
