package dev.activityv4.event;

public final class InventoryEvents {
    private InventoryEvents() {
    }

    public static final class SlotUpdateEvent {
        public final int slot;

        public SlotUpdateEvent(int slot) {
            this.slot = slot;
        }
    }

    public static final class InventorySyncEvent {
        public static final InventorySyncEvent INSTANCE = new InventorySyncEvent();

        private InventorySyncEvent() {
        }
    }
}
