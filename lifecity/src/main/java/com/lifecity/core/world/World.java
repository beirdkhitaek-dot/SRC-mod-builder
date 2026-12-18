package com.lifecity.core.world;

import com.lifecity.core.bank.AccountType;
import com.lifecity.core.bank.Ledger;
import com.lifecity.core.bank.LoanBook;
import com.lifecity.core.biz.Business;
import com.lifecity.core.crime.CrimeEvent;
import com.lifecity.core.market.Market;
import com.lifecity.core.poi.Poi;
import com.lifecity.core.poi.PoiType;
import com.lifecity.core.prop.Property;
import com.lifecity.core.sim.CitizenRecord;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The whole persistent simulation state, free of Minecraft types so it can be unit tested. */
public final class World {
    public static final int SCHEMA = 2;
    public static final int MAX_CRIMES = 500, MAX_INCIDENTS = 100;

    public final Ledger ledger = new Ledger();
    public final LoanBook loans = new LoanBook();
    public final Market market = new Market();
    public final Map<UUID, PlayerRecord> players = new LinkedHashMap<>();
    public final Map<UUID, CitizenRecord> citizens = new LinkedHashMap<>();
    public final Map<UUID, Poi> pois = new LinkedHashMap<>();
    public final Map<UUID, Business> businesses = new LinkedHashMap<>();
    public final Map<UUID, Property> properties = new LinkedHashMap<>();
    public final List<CrimeEvent> crimes = new ArrayList<>();
    public final Map<UUID, Heat> heat = new LinkedHashMap<>();
    public final List<Incident> incidents = new ArrayList<>();
    public long nextCrimeId = 1, nextIncidentId = 1;
    public long lastDay = -1;
    public long lastSimTick;

    public PlayerRecord player(UUID id, String name) {
        PlayerRecord p = players.get(id);
        if (p == null) {
            p = new PlayerRecord(); p.id = id; p.name = name == null ? "" : name;
            players.put(id, p);
            ledger.open(id, AccountType.PERSONAL, p.name);
            ledger.mintToAccount(id, 1000, com.lifecity.core.bank.TxType.ADJUST, "Welcome to the city", 0);
            ledger.mintCash(p.wallet, 250);
        } else if (name != null && !name.isEmpty() && !name.equals(p.name)) { p.name = name; var a = ledger.get(id); if (a != null) a.name = name; }
        return p;
    }

    public Set<String> citizenNames() { Set<String> s = new HashSet<>(); for (CitizenRecord c : citizens.values()) s.add(c.name); return s; }

    public List<Poi> poisOf(PoiType t) { List<Poi> out = new ArrayList<>(); for (Poi p : pois.values()) if (p.type == t) out.add(p); return out; }
    public Poi nearest(PoiType t, String dim, double x, double y, double z) {
        Poi best = null; double bd = Double.MAX_VALUE;
        for (Poi p : pois.values()) {
            if (p.type != t || !p.dim.equals(dim)) continue;
            double d = p.dist2((int) x, (int) y, (int) z);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }
    public Business businessAtPoi(UUID poiId) { Poi p = pois.get(poiId); return p == null || p.link == null ? null : businesses.get(p.link); }
    public Property propertyAtPoi(UUID poiId) { Poi p = pois.get(poiId); return p == null || p.link == null ? null : properties.get(p.link); }

    public CrimeEvent crime(long id) { for (CrimeEvent c : crimes) if (c.id == id) return c; return null; }
    public void addCrime(CrimeEvent e) {
        e.id = nextCrimeId++; crimes.add(e);
        while (crimes.size() > MAX_CRIMES) crimes.remove(0);
    }
    public Incident addIncident(Incident i) {
        i.id = nextIncidentId++; incidents.add(i);
        while (incidents.size() > MAX_INCIDENTS) incidents.remove(0);
        return i;
    }
    public int employedCitizens() { int n = 0; for (CitizenRecord c : citizens.values()) if (c.job.employed()) n++; return n; }
    public double unemployment() {
        int adults = 0, jobless = 0;
        for (CitizenRecord c : citizens.values()) { if (c.age < 18 || c.age >= 65) continue; adults++; if (!c.job.employed()) jobless++; }
        return adults == 0 ? 0 : (double) jobless / adults;
    }
}
