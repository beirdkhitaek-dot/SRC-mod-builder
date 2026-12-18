package com.lifecity.core.job;

import com.lifecity.core.poi.PoiType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class JobDef {
    public enum Category { PUBLIC_SAFETY, HEALTH, TRANSPORT, TRADES, RETAIL, FOOD, PRIMARY, INDUSTRY, OFFICE, EDUCATION, BUSINESS }

    public final String id, title, desc;
    public final Category category;
    public final PoiType site;
    public final long shiftWage;
    public final boolean interview, publicSector;
    public final int minRep;
    public final Education minEdu;
    public final Set<License> licenses;
    public final Map<Skill, Integer> skills;
    public final String[] rankTitles;
    public final List<TaskTemplate> tasks;
    /** Item ids handed to the worker at clock-in if missing, as "id:count". */
    public final List<String> supplies;
    public final Skill trains;

    private JobDef(Builder b) {
        id = b.id; title = b.title; desc = b.desc; category = b.cat; site = b.site; shiftWage = b.wage; interview = b.interview;
        publicSector = b.pub; minRep = b.rep; minEdu = b.edu; licenses = b.licenses; skills = b.skills; rankTitles = b.ranks;
        tasks = List.copyOf(b.tasks); supplies = List.copyOf(b.supplies); trains = b.trains;
    }

    /** Human-readable list of unmet requirements; empty means eligible. */
    public List<String> unmet(Qualifier q) {
        List<String> out = new ArrayList<>();
        if (q.reputation() < minRep) out.add("Reputation " + minRep + " (you have " + q.reputation() + ")");
        if (q.education().level < minEdu.level) out.add(minEdu.label);
        for (License l : licenses) if (!q.hasLicense(l)) out.add(l.label);
        for (var e : skills.entrySet()) if (q.skillLevel(e.getKey()) < e.getValue()) out.add(e.getKey().label + " level " + e.getValue());
        return out;
    }

    public static Builder builder(String id, String title, Category cat, PoiType site, long wage) { return new Builder(id, title, cat, site, wage); }

    public static final class Builder {
        final String id, title; final Category cat; final PoiType site; final long wage;
        String desc = ""; boolean interview = true, pub; int rep; Education edu = Education.NONE; Skill trains;
        final Set<License> licenses = EnumSet.noneOf(License.class);
        final Map<Skill, Integer> skills = new EnumMap<>(Skill.class);
        String[] ranks = {"Trainee", "Associate", "Senior", "Lead"};
        final List<TaskTemplate> tasks = new ArrayList<>();
        final List<String> supplies = new ArrayList<>();
        Builder(String id, String title, Category cat, PoiType site, long wage) { this.id = id; this.title = title; this.cat = cat; this.site = site; this.wage = wage; }
        public Builder desc(String d) { desc = d; return this; }
        public Builder noInterview() { interview = false; return this; }
        public Builder publicSector() { pub = true; return this; }
        public Builder rep(int r) { rep = r; return this; }
        public Builder edu(Education e) { edu = e; return this; }
        public Builder license(License l) { licenses.add(l); return this; }
        public Builder skill(Skill s, int lvl) { skills.put(s, lvl); return this; }
        public Builder trains(Skill s) { trains = s; return this; }
        public Builder ranks(String a, String b, String c, String d) { ranks = new String[]{a, b, c, d}; return this; }
        public Builder task(TaskKind k, String label, String target, int min, int max, int xp) { tasks.add(new TaskTemplate(k, label, target, min, max, xp)); return this; }
        public Builder supply(String itemId, int n) { supplies.add(itemId + ":" + n); return this; }
        public JobDef build() { return new JobDef(this); }
    }
}
