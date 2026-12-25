package dev.activityv4.event;

public final class TickEvents {
    public static final StartTickEvent START_TICK = new StartTickEvent();
    public static final EndTickEvent END_TICK = new EndTickEvent();

    private TickEvents() {
    }

    public static final class StartTickEvent {
        private StartTickEvent() {
        }
    }

    public static final class EndTickEvent {
        private EndTickEvent() {
        }
    }
}
