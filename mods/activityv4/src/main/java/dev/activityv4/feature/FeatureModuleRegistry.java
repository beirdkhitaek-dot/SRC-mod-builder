package dev.activityv4.feature;

import dev.activityv4.event.ConnectionEvents;
import dev.activityv4.event.EventBus;
import dev.activityv4.event.InputEvents;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;

public final class FeatureModuleRegistry {
    private static final List<FeatureModule> MODULES = new ArrayList<FeatureModule>();

    private FeatureModuleRegistry() {
    }

    public static void register(FeatureModule module) {
        for (FeatureModule existing : MODULES) {
            if (!existing.moduleId.equals(module.moduleId)) continue;
            String duplicateId = module.moduleId;
            throw new IllegalStateException("Two Activity v4 modules called " + duplicateId);
        }
        MODULES.add(module);
    }

    public static List<FeatureModule> allModules() {
        return Collections.unmodifiableList(MODULES);
    }

    public static List<FeatureModule> modulesIn(FeatureCategory category) {
        ArrayList<FeatureModule> matches = new ArrayList<FeatureModule>();
        for (FeatureModule module : MODULES) {
            if (module.category != category) continue;
            matches.add(module);
        }
        return matches;
    }

    public static FeatureModule findById(String moduleId) {
        for (FeatureModule module : MODULES) {
            if (!module.moduleId.equals(moduleId)) continue;
            return module;
        }
        return null;
    }

    public static <T extends FeatureModule> T findByType(Class<T> moduleType) {
        for (FeatureModule module : MODULES) {
            if (!moduleType.isInstance(module)) continue;
            return (T)((FeatureModule)moduleType.cast(module));
        }
        return null;
    }

    public static void restoreEnabledState(FeatureModule module, boolean wasEnabled) {
        module.restoreEnabled(wasEnabled);
    }

    static void restoreKeyCode(FeatureModule module, int keyCode) {
        module.keybind.loadKeyCode(keyCode);
    }

    public static void subscribeEvents() {
        EventBus.subscribe(FeatureModuleRegistry.class, InputEvents.KeyInputEvent.class, FeatureModuleRegistry::handleKeyInput);
        EventBus.subscribe(FeatureModuleRegistry.class, ConnectionEvents.JoinEvent.class, joinEvent -> MODULES.forEach(FeatureModule::handleServerJoin));
        EventBus.subscribe(FeatureModuleRegistry.class, ConnectionEvents.DisconnectEvent.class, leaveEvent -> MODULES.forEach(FeatureModule::handleServerLeave));
    }

    private static void handleKeyInput(InputEvents.KeyInputEvent keyEvent) {
        if (keyEvent.isPress() && keyEvent.key != 0) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen == null && client.player != null) {
                for (FeatureModule module : MODULES) {
                    if (!module.keybind.matches(keyEvent.key)) continue;
                    module.toggle();
                }
            }
        }
    }
}
