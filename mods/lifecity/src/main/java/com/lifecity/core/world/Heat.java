package com.lifecity.core.world;

/** What police currently know about a suspect. */
public final class Heat {
    public double value;
    public long lastSeenTick;
    public String dim = "";
    public int x, y, z;
    public boolean sighted;
}
