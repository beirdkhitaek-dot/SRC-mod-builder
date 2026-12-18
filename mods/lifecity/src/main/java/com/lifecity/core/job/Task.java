package com.lifecity.core.job;

import java.util.UUID;

/** One objective of a shift. Progress is advanced only by server-verified events. */
public final class Task {
    public TaskKind kind = TaskKind.GOTO;
    public String label = "", target = "", dim = "", aux = "";
    public int goal = 1, progress, xp;
    public int x, y, z, radius = 6;
    /** Temporary world content spawned for this task (patient, customer, vehicle, ...). */
    public UUID entity;
    public int dwell;

    public boolean done() { return progress >= goal; }
    public boolean hasWaypoint() { return !dim.isEmpty(); }
}
