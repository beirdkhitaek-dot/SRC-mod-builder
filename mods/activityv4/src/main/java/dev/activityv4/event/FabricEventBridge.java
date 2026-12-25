package dev.activityv4.event;

import dev.activityv4.feature.option.SettingsChangeNotifier;
import dev.activityv4.render.ThroughWallRenderer;
import dev.activityv4.render.WorldToScreenProjector;
import dev.activityv4.render.marker.FlightCircleRenderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

public final class FabricEventBridge {
    private static final ThroughWallRenderer WORLD_RENDERER = new ThroughWallRenderer();

    private FabricEventBridge() {
    }

    public static void registerCallbacks() {
        ClientTickEvents.START_CLIENT_TICK.register(startTickClient -> EventBus.post(TickEvents.START_TICK));
        ClientTickEvents.END_CLIENT_TICK.register(endTickClient -> EventBus.post(TickEvents.END_TICK));
        ClientPlayConnectionEvents.JOIN.register((joinHandler, packetSender, joinClient) -> joinClient.execute(() -> EventBus.post(ConnectionEvents.JoinEvent.INSTANCE)));
        ClientPlayConnectionEvents.DISCONNECT.register((disconnectHandler, disconnectClient) -> disconnectClient.execute(() -> {
            EventBus.post(ConnectionEvents.DisconnectEvent.INSTANCE);
            SettingsChangeNotifier.flush();
        }));
        ClientLifecycleEvents.CLIENT_STOPPING.register(stoppingClient -> SettingsChangeNotifier.flush());
        ClientEntityEvents.ENTITY_LOAD.register((entity, entityWorld) -> {
            if (EventBus.hasListeners(EntityEvents.EntityLoadEvent.class)) {
                EventBus.post(new EntityEvents.EntityLoadEvent(entity));
            }
        });
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(FabricEventBridge::renderWorld);
        HudElementRegistry.addLast(Identifier.of("activity_v4_extensions", "hud"), (drawContext, tickCounter) -> {
            if (EventBus.hasListeners(RenderEvents.HudRenderEvent.class)) {
                RenderEvents.HudRenderEvent hudEvent = RenderEvents.HudRenderEvent.INSTANCE;
                hudEvent.drawContext = drawContext;
                hudEvent.tickDelta = tickCounter.getTickProgress(true);
                EventBus.post(hudEvent);
            }
        });
    }

    static void renderWorld(WorldRenderContext context) {
        if (context == null) {
            return;
        }
        WorldRenderState worldState = context.worldState();
        if (worldState == null) {
            return;
        }
        CameraRenderState cameraState = worldState.cameraRenderState;
        if (cameraState == null || cameraState.pos == null) {
            return;
        }
        OrderedRenderCommandQueue commandQueue = context.commandQueue();
        MatrixStack matrices = context.matrices();
        if (commandQueue == null || matrices == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null || client.gameRenderer == null) {
            return;
        }
        Camera camera = client.gameRenderer.getCamera();
        if (camera == null) {
            return;
        }
        float tickDelta = client.getRenderTickCounter().getTickProgress(true);
        WorldToScreenProjector.captureCamera(cameraState.pos, new Matrix4f().rotation((Quaternionfc)new Quaternionf((Quaternionfc)camera.getRotation()).conjugate()), client.gameRenderer.getBasicProjectionMatrix(client.gameRenderer.getFov(camera, tickDelta, true)));
        if (FlightCircleRenderer.enabled(EventBus.hasListeners(RenderEvents.WorldRenderEvent.class))) {
            RenderEvents.WorldRenderEvent renderEvent = RenderEvents.WorldRenderEvent.INSTANCE;
            renderEvent.shapeRenderer = WORLD_RENDERER;
            renderEvent.tickDelta = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);
            WORLD_RENDERER.beginFrame();
            FlightCircleRenderer.before(renderEvent);
            try {
                EventBus.post(renderEvent);
            }
            finally {
                WORLD_RENDERER.submitBatches(commandQueue, matrices);
            }
        }
    }
}
