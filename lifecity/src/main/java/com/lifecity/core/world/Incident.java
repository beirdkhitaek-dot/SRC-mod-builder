package com.lifecity.core.world;

import java.util.UUID;

/** A dispatch call: something needs an emergency service. */
public final class Incident {
    public enum Kind { POLICE, MEDICAL, FIRE }
    public long id;
    public Kind kind = Kind.POLICE;
    public String dim = "";
    public int x, y, z;
    public long tick;
    public UUID caller, subject;
    public long crimeId;
    public int hp = 100;
    public boolean assigned, resolved;
    public String note = "";
}
