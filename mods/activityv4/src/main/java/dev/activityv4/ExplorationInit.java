package dev.activityv4;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.activityv4.debug.ActivityDebugModule;
import dev.activityv4.feature.ExtensionBootstrap;
import dev.activityv4.license.LicenseVerifier;
import dev.activityv4.module.Module;
import dev.activityv4.module.adapter.ExtensionModuleAdapter;
import dev.activityv4.module.setting.ActionSetting;
import dev.activityv4.module.setting.Setting;
import dev.activityv4.render.marker.FlightCircleRenderer;
import dev.activityv4.rtp.RtpBypassSource;
import dev.activityv4.ui.screen.FinderVisualsScreen;
import dev.activityv4.ui.screen.HomeMenuScreen;
import dev.activityv4.waypoint.WaypointSession;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ExplorationInit
implements ClientModInitializer {
    public static ActivityDebugModule sightings;
    public static ExtensionModuleAdapter pinpoint;
    static WaypointSession evidence;
    static Properties prefs;

    public static boolean backgroundRtp() {
        return sightings != null && sightings.isEnabled() && ((RtpBypassSource)sightings).bypassRtpActive() || pinpoint != null && pinpoint.isEnabled() && ((RtpBypassSource)((Object)pinpoint.source())).bypassRtpActive();
    }

    public static WaypointSession waypoints() {
        return evidence;
    }

    static long timeMillis() {
        return System.nanoTime() / 1000000L;
    }

    public static void teleportApplied(ClientPlayNetworkHandler networkHandler) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (sightings != null && client.isOnThread() && client.getNetworkHandler() == networkHandler) {
            sightings.positionApplied(ExplorationInit.timeMillis());
        }
    }

    public void onInitializeClient() {
        if (!LicenseVerifier.start()) {
            return;
        }
        FlightCircleRenderer.testKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.activity_edge.test", 297, KeyBinding.Category.GAMEPLAY));
        sightings = new ActivityDebugModule();
        evidence = new WaypointSession();
        pinpoint = new ExtensionModuleAdapter(ExtensionBootstrap.modules().getFirst());
        ExplorationInit.restore();
        FlightCircleRenderer.menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.activity_edge.menu", 344, KeyBinding.Category.GAMEPLAY));
        FinderVisualsScreen.loadRadius();
        KeyBinding menuKeyBinding = FlightCircleRenderer.menuKey;
        ClientTickEvents.END_CLIENT_TICK.register(tickClient -> {
            FlightCircleRenderer.tick();
            pinpoint.sync();
            sightings.tick(ExplorationInit.timeMillis());
            while (menuKeyBinding.wasPressed()) {
                if (tickClient.currentScreen != null) continue;
                tickClient.setScreen(new HomeMenuScreen());
            }
        });
        HudElementRegistry.addLast(Identifier.of("activity_v4", "debug"), (drawContext, tickCounter) -> FlightCircleRenderer.overlay(drawContext));
        ClientPlayConnectionEvents.DISCONNECT.register((disconnectHandler, disconnectClient) -> {
            sightings.disconnected();
            pinpoint.disconnected();
            evidence.connectionEnded();
        });
        ClientSendMessageEvents.ALLOW_CHAT.register(chatMessage -> {
            if (!chatMessage.equals(".pb") && !chatMessage.startsWith(".pb ")) {
                return true;
            }
            try {
                ExplorationInit.command(chatMessage.trim().split("\\s+", 4));
            }
            catch (IOException | RuntimeException commandError) {
                String errorMessage = commandError.getMessage();
                ExplorationInit.showChatMessage("Could not apply command: " + errorMessage);
            }
            return false;
        });
    }

    public static void showChatMessage(String message) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null) {
            player.sendMessage(Text.literal(message), false);
        }
    }

    public static Path settingsFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("activity-v4.properties");
    }

    public static int hudOffset(String axis) {
        try {
            String axisName = axis;
            return Integer.parseInt(prefs.getProperty("hud." + axisName, "8"));
        }
        catch (NumberFormatException invalidNumber) {
            return 8;
        }
    }

    static void restore() {
        if (!Files.isRegularFile(ExplorationInit.settingsFile())) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(ExplorationInit.settingsFile());){
            prefs.load(reader);
        }
        catch (Exception loadError) {
            String errorText = String.valueOf(loadError);
            System.err.println("Activity V4 settings: " + errorText);
            return;
        }
        for (String moduleKey : List.of("debug", "pinpoint")) {
            Module module = moduleKey.equals("debug") ? sightings : pinpoint;
            for (Setting<?> setting : module.getSettings()) {
                String settingName = setting.getName();
                String keyPrefix = moduleKey;
                String storedValue = prefs.getProperty(keyPrefix + "." + settingName);
                if (storedValue == null || !ExplorationInit.persist(setting)) continue;
                try {
                    setting.fromJson((JsonElement)ExplorationInit.typed(setting, storedValue));
                }
                catch (RuntimeException ignoredError) {}
            }
        }
    }

    static boolean persist(Setting<?> setting) {
        return !(setting instanceof ActionSetting) && !setting.getName().toLowerCase(Locale.ROOT).contains("rtp");
    }

    static void save() throws IOException {
        Path targetFile = ExplorationInit.settingsFile();
        Path tempFile = Files.createTempFile(targetFile.getParent(), "activity_v4", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile);){
                prefs.store(writer, "Activity V4");
            }
            Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
        }
        finally {
            Files.deleteIfExists(tempFile);
        }
    }

    static void command(String[] parts) throws IOException {
        String action;
        if (parts.length >= 2 && parts[1].equals("hud")) {
            if (parts.length != 4) {
                ExplorationInit.showChatMessage("Use .pb hud <x> <y>");
                return;
            }
            int hudX = Integer.parseInt(parts[2]);
            int hudY = Integer.parseInt(parts[3]);
            prefs.setProperty("hud.x", String.valueOf(Math.max(0, hudX)));
            prefs.setProperty("hud.y", String.valueOf(Math.max(0, hudY)));
            ExplorationInit.save();
            ExplorationInit.showChatMessage("Pinpoint HUD position saved.");
            return;
        }
        if (parts.length < 2 || !parts[1].equals("debug") && !parts[1].equals("pinpoint")) {
            ExplorationInit.showChatMessage(".pb debug | .pb pinpoint   -   on, off, list");
            return;
        }
        Module selectedModule = parts[1].equals("debug") ? sightings : pinpoint;
        action = parts.length < 3 ? "list" : parts[2];
        if (action.equals("on") || action.equals("off")) {
            selectedModule.setEnabled(action.equals("on"));
            String stateLabel = selectedModule.isEnabled() ? "on" : "off";
            String moduleArgument = parts[1];
            ExplorationInit.showChatMessage(moduleArgument + " " + stateLabel);
            return;
        }
        List<Setting<?>> settings = selectedModule.getSettings();
        if (action.equals("list")) {
            int page = parts.length < 4 ? 1 : Integer.parseInt(parts[3]);
            int pageCount = (settings.size() + 7) / 8;
            if (page < 1 || page > pageCount) {
                int lastPage = pageCount;
                ExplorationInit.showChatMessage("Choose a page from 1 to " + lastPage);
                return;
            }
            String moduleCommand = parts[1];
            int totalPages = pageCount;
            int shownPage = page;
            String moduleTitle = parts[1];
            ExplorationInit.showChatMessage(moduleTitle + " settings " + shownPage + "/" + totalPages + "   \u2022   .pb " + moduleCommand + " list <page>");
            for (int settingIndex = (page - 1) * 8; settingIndex < Math.min(page * 8, settings.size()); ++settingIndex) {
                Setting<?> listedSetting = settings.get(settingIndex);
                String listedValue = String.valueOf(listedSetting.get());
                String listedName = listedSetting.getName();
                int listNumber = settingIndex + 1;
                ExplorationInit.showChatMessage(listNumber + ". " + listedName + " = " + listedValue);
            }
            return;
        }
        int chosenIndex = Integer.parseInt(action) - 1;
        if (chosenIndex < 0 || chosenIndex >= settings.size()) {
            ExplorationInit.showChatMessage("Unknown setting number");
            return;
        }
        Setting<?> chosenSetting = settings.get(chosenIndex);
        if (parts.length < 4) {
            String currentValue = String.valueOf(chosenSetting.get());
            String description = chosenSetting.getDescription();
            String chosenName = chosenSetting.getName();
            ExplorationInit.showChatMessage(chosenName + ": " + description + "   \u2022   " + currentValue);
            return;
        }
        if (chosenSetting instanceof ActionSetting) {
            ActionSetting actionSetting = (ActionSetting)chosenSetting;
            if (parts[3].equals("run")) {
                actionSetting.run();
            } else {
                ExplorationInit.showChatMessage("Use run for this action.");
            }
            return;
        }
        if (chosenSetting.get() instanceof Boolean && !Set.of("true", "false").contains(parts[3])) {
            ExplorationInit.showChatMessage("Enter true or false.");
            return;
        }
        ExplorationInit.applyValue(parts[1], chosenSetting, parts[3]);
        String newValue = String.valueOf(chosenSetting.get());
        String updatedName = chosenSetting.getName();
        ExplorationInit.showChatMessage(updatedName + " = " + newValue);
    }

    static JsonPrimitive typed(Setting<?> setting, String rawValue) {
        if (setting.get() instanceof Boolean) {
            return new JsonPrimitive(Boolean.valueOf(Boolean.parseBoolean(rawValue)));
        }
        if (setting.get() instanceof Number) {
            double number = Double.parseDouble(rawValue);
            if (!Double.isFinite(number)) {
                throw new IllegalArgumentException("Enter a finite number");
            }
            return new JsonPrimitive((Number)number);
        }
        return new JsonPrimitive(rawValue);
    }

    public static void applyValue(String moduleKey, Setting<?> setting, String rawValue) throws IOException {
        setting.fromJson((JsonElement)ExplorationInit.typed(setting, rawValue));
        pinpoint.sync();
        if (ExplorationInit.persist(setting)) {
            String savedName = setting.getName();
            String savedPrefix = moduleKey;
            prefs.setProperty(savedPrefix + "." + savedName, String.valueOf(setting.get()));
            ExplorationInit.save();
        }
    }

    static {
        prefs = new Properties();
    }
}
