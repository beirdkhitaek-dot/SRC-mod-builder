package com.lifecity.core.prop;

import com.lifecity.core.poi.PoiType;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class Property {
    public UUID id;
    public String name = "Home";
    public PoiType kind = PoiType.HOME;
    public UUID poi;
    public String dim = "";
    /** Protected box (inclusive). */
    public int minX, minY, minZ, maxX, maxY, maxZ;
    public long price = 20000, rent = 40;
    public UUID owner, tenant;
    public final Set<UUID> keys = new LinkedHashSet<>();
    public boolean forSale = true, forRent = true, powerOn = true;
    public int level = 1, unpaidDays, storageSlots = 27;

    public boolean contains(String d, int x, int y, int z) {
        return dim.equals(d) && x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }
    public boolean canAccess(UUID p) { return p != null && (p.equals(owner) || p.equals(tenant) || keys.contains(p)); }
    public UUID resident() { return tenant != null ? tenant : owner; }
    public boolean hotel() { return kind == PoiType.HOTEL; }
    public long utilities() { return 12 + 6L * level; }
    public long upgradeCost() { return level >= 3 ? -1 : price / 4 * level; }
}
