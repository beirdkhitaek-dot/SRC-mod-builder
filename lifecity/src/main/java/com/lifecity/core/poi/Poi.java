package com.lifecity.core.poi;

import java.util.UUID;

/** A registered place in the world. Positions are in the dimension named by {@code dim}. */
public final class Poi {
    public UUID id;
    public PoiType type;
    public String name;
    public String dim;
    public int x, y, z;
    public int radius = 12;
    /** Linked business or property id, if any. */
    public UUID link;

    public Poi() {}
    public Poi(UUID id, PoiType type, String name, String dim, int x, int y, int z, int radius) {
        this.id = id; this.type = type; this.name = name; this.dim = dim; this.x = x; this.y = y; this.z = z; this.radius = radius;
    }
    public double dist2(int px, int py, int pz) { double dx = x - px, dy = y - py, dz = z - pz; return dx * dx + dy * dy + dz * dz; }
    public boolean contains(String d, int px, int py, int pz) { return dim.equals(d) && dist2(px, py, pz) <= (double) radius * radius; }
}
