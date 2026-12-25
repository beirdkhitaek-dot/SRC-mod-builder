package dev.activityv4.event;

import dev.activityv4.render.ThroughWallRenderer;
import net.minecraft.client.gui.DrawContext;

public final class RenderEvents {
    private RenderEvents() {
    }

    public static final class WorldRenderEvent {
        public static final WorldRenderEvent INSTANCE = new WorldRenderEvent();
        public ThroughWallRenderer shapeRenderer;
        public float tickDelta;

        private WorldRenderEvent() {
        }
    }

    public static final class HudRenderEvent {
        public static final HudRenderEvent INSTANCE = new HudRenderEvent();
        public DrawContext drawContext;
        public float tickDelta;

        private HudRenderEvent() {
        }
    }
}
