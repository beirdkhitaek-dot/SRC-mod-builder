package dev.activityv4.event;

public enum EventPriority {
    FIRST(200),
    HIGH(100),
    NORMAL(0),
    LOW(-100),
    LAST(-200);

    final int weight;

    private EventPriority(int weight) {
        this.weight = weight;
    }
}
