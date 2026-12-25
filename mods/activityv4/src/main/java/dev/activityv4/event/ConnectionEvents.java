package dev.activityv4.event;

public final class ConnectionEvents {
    private ConnectionEvents() {
    }

    public static final class DisconnectEvent {
        public static final DisconnectEvent INSTANCE = new DisconnectEvent();

        private DisconnectEvent() {
        }
    }

    public static final class JoinEvent {
        public static final JoinEvent INSTANCE = new JoinEvent();

        private JoinEvent() {
        }
    }
}
