package com.lifecity.core.crime;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A crime that has happened. Police only learn about it through witnesses, officers or evidence. */
public final class CrimeEvent {
    public enum State { OPEN, SUSPECT_KNOWN, ARRESTED, CLOSED }
    public long id;
    public CrimeType type = CrimeType.THEFT;
    public UUID suspect, victim;
    public String dim = "";
    public int x, y, z;
    public long tick;
    public State state = State.OPEN;
    /** Evidence strength 0..100 gathered at the scene or from witnesses. */
    public int evidence;
    public boolean reported, sceneProcessed;
    public final List<UUID> witnesses = new ArrayList<>();
}
