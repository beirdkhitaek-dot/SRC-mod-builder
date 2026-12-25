package dev.activityv4.feature;

import dev.activityv4.event.FabricEventBridge;
import dev.activityv4.finder.ActivityFinderModule;
import dev.activityv4.network.AutoReconnect;
import dev.activityv4.ui.notification.NotificationHudHooks;
import java.util.List;
import net.minecraft.client.MinecraftClient;

public final class ExtensionBootstrap {
    public static final MinecraftClient CLIENT = MinecraftClient.getInstance();
    public static final String VERSION = "r97";
    private static boolean initialized;

    public static synchronized List<FeatureModule> modules() {
        if (!initialized) {
            initialized = true;
            FeatureModuleRegistry.register(new ActivityFinderModule());
            NoOpStartupHook.initialize();
            AutoReconnect.registerListeners();
            NotificationHudHooks.registerListeners();
            FeatureModuleRegistry.subscribeEvents();
            FabricEventBridge.registerCallbacks();
        }
        return FeatureModuleRegistry.allModules();
    }
}
