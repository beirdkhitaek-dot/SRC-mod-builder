package com.lifecity.core.job;

/** The activities a shift is made of. Each is verified on the server from real game events. */
public enum TaskKind {
    PATROL("Patrol checkpoints"), RESPOND("Respond to a call"), GOTO("Travel to location"), DELIVER("Deliver a parcel"),
    TRANSPORT("Drive a passenger"), INVESTIGATE("Investigate a scene"), FLY_TO("Fly to waypoint"),
    BREAK_BLOCKS("Harvest / mine"), PLACE_BLOCKS("Build"), HAND_IN("Hand in goods"), SERVE("Serve customers"),
    TREAT("Treat patients"), EXTINGUISH("Put out fires"), REPAIR("Repair vehicles"), MINIGAME("Complete work questions");
    public final String label;
    TaskKind(String label) { this.label = label; }
}
