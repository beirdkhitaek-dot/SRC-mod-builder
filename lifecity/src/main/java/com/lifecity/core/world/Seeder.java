package com.lifecity.core.world;

import com.lifecity.core.bank.AccountType;
import com.lifecity.core.bank.TxType;
import com.lifecity.core.biz.BizType;
import com.lifecity.core.biz.Business;
import com.lifecity.core.poi.Poi;
import com.lifecity.core.poi.PoiType;
import com.lifecity.core.prop.Property;
import com.lifecity.core.sim.CitizenRecord;
import com.lifecity.core.sim.NameGen;
import com.lifecity.core.sim.Personality;
import java.util.Random;
import java.util.UUID;

/** Creates POIs with their linked business/property, and citizens with unique identities. */
public final class Seeder {
    private Seeder() {}

    /** Register a POI; residential types get a Property, business types a city-run Business. */
    public static Poi addPoi(World w, PoiType type, String name, String dim, int x, int y, int z, int radius) {
        Poi p = new Poi(UUID.randomUUID(), type, name, dim, x, y, z, radius);
        if (type.residential) {
            Property pr = new Property();
            pr.id = UUID.randomUUID(); pr.name = name; pr.kind = type; pr.poi = p.id; pr.dim = dim;
            int r = Math.max(3, Math.min(radius, 8));
            pr.minX = x - r; pr.maxX = x + r; pr.minY = y - 3; pr.maxY = y + 8; pr.minZ = z - r; pr.maxZ = z + r;
            pr.price = type == PoiType.HOME ? 24000 : type == PoiType.APARTMENT ? 11000 : 0;
            pr.rent = type == PoiType.HOME ? 45 : type == PoiType.APARTMENT ? 25 : 30;
            pr.forSale = type != PoiType.HOTEL; pr.forRent = true;
            p.link = pr.id; w.properties.put(pr.id, pr);
        } else {
            BizType bt = BizType.forPoi(type);
            if (bt != null) {
                Business b = new Business();
                b.id = UUID.randomUUID(); b.name = name; b.type = bt; b.poi = p.id;
                p.link = b.id; w.businesses.put(b.id, b);
                w.ledger.open(b.id, AccountType.BUSINESS, name);
                w.ledger.transfer(com.lifecity.core.bank.Ledger.TREASURY, b.id, 2000, TxType.SUBSIDY, "Opening float", 0, null);
            }
        }
        w.pois.put(p.id, p);
        return p;
    }

    public static void removePoi(World w, UUID id) {
        Poi p = w.pois.remove(id);
        if (p == null || p.link == null) return;
        w.properties.remove(p.link); w.businesses.remove(p.link);
        for (CitizenRecord c : w.citizens.values()) { if (id.equals(c.job.workplace)) c.job.end(w.lastDay, false); if (p.link.equals(c.home)) c.home = null; }
    }

    /** Create one citizen who rents (or lives in) the given residential property. Returns null if it is taken. */
    public static CitizenRecord addCitizen(World w, Random rnd, Property home) {
        if (home != null && home.resident() != null) return null;
        CitizenRecord c = new CitizenRecord();
        do { c.id = new UUID(rnd.nextLong(), rnd.nextLong()); } while (w.citizens.containsKey(c.id) || w.players.containsKey(c.id));
        c.female = rnd.nextBoolean();
        c.name = NameGen.generate(rnd, c.female, w.citizenNames());
        c.age = 19 + rnd.nextInt(50);
        c.skin = rnd.nextInt(8);
        c.personality = Personality.random(rnd);
        c.needs.food = 50 + rnd.nextInt(50); c.needs.water = 50 + rnd.nextInt(50);
        w.ledger.open(c.id, AccountType.PERSONAL, c.name);
        w.ledger.mintToAccount(c.id, 200 + rnd.nextInt(600), TxType.ADJUST, "Starting funds", 0);
        if (home != null) {
            home.tenant = c.id; home.forRent = false; c.home = home.id;
            Poi p = w.pois.get(home.poi);
            if (p != null) { c.dim = p.dim; c.x = p.x + 0.5; c.y = p.y; c.z = p.z + 0.5; c.placed = true; }
        }
        w.citizens.put(c.id, c);
        return c;
    }

    /** Fill all vacant residential properties up to {@code max} citizens. */
    public static int populate(World w, Random rnd, int max) {
        int n = 0;
        for (Property p : w.properties.values()) {
            if (w.citizens.size() >= max) break;
            if (p.hotel() || p.resident() != null) continue;
            if (addCitizen(w, rnd, p) != null) n++;
        }
        return n;
    }
}
