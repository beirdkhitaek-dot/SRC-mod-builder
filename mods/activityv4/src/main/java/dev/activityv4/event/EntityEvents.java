package dev.activityv4.event;

import net.minecraft.entity.Entity;

public final class EntityEvents {
    private EntityEvents() {
    }

    public static final class EntityLoadEvent {
        public final Entity entity;

        public EntityLoadEvent(Entity entity) {
            this.entity = entity;
        }
    }
}
