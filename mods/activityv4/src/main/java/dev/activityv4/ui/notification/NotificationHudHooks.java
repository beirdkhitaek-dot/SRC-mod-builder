package dev.activityv4.ui.notification;

import dev.activityv4.event.ConnectionEvents;
import dev.activityv4.event.EventBus;
import dev.activityv4.event.EventPriority;
import dev.activityv4.event.RenderEvents;
import net.minecraft.client.gui.DrawContext;

public final class NotificationHudHooks {
    private static boolean registered;

    private NotificationHudHooks() {
    }

    public static void registerListeners() {
        if (!registered) {
            registered = true;
            EventBus.subscribeWithPriority(NotificationHudHooks.class, RenderEvents.HudRenderEvent.class, EventPriority.LAST, hudEvent -> {
                DrawContext context = hudEvent.drawContext;
                HudNotifications.renderAll(context, context.getScaledWindowWidth(), context.getScaledWindowHeight());
            });
            EventBus.subscribe(NotificationHudHooks.class, ConnectionEvents.DisconnectEvent.class, disconnectEvent -> HudNotifications.dismissAll());
        }
    }
}
