package dev.ferroe;

import dev.ferroe.config.ConfigManager;
import dev.ferroe.config.ConfigStore;
import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.hud.HudManager;
import dev.ferroe.module.Category;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.client.ClickGuiModule;
import dev.ferroe.module.modules.misc.FreecamModule;
import dev.ferroe.hud.NotificationManager;
import dev.ferroe.render.BlockEspRenderer;
import dev.ferroe.render.HoleEspRenderer;
import dev.ferroe.render.JumpCircleRenderer;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.StorageEspRenderer;
import dev.ferroe.render.SusChunkRenderer;
import dev.ferroe.spotify.SpotifyService;
import dev.ferroe.module.modules.donut.ServerLightCache;
import dev.ferroe.module.modules.render.TargetLock;
import dev.ferroe.theme.SoundSettings;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.UiSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.helpers.NOPLogger;

public final class FerroeClient implements ClientModInitializer {
    public static final String MOD_ID = "ferroclient";
    public static final String NAME = "Ferroe Client";
    public static final String VERSION = "1.1.0";
    /** Silent — no client log spam. */
    public static final Logger LOGGER = NOPLogger.NOP_LOGGER;

    private static ThemeManager themes;
    private static SoundSettings soundSettings;
    private static ModuleManager modules;
    private static NotificationManager notifications;
    private static HudManager hud;
    private static ConfigManager config;
    private static ConfigStore configStore;
    private static SpotifyService spotify;
    /**
     * Ticks left before the world scans are re-primed after a join.
     * <p>
     * JOIN fires as soon as the play handler is ready, which is well before the
     * surrounding chunks have arrived. Clearing the ESP caches there and never
     * re-priming meant a relog could leave Storage ESP with nothing to draw —
     * and relogging is exactly the technique used to pull in chunks below
     * deepslate, so the module has to come back on its own.
     */
    private static int reprimeScansIn;

    public static ThemeManager themes() { return themes; }
    public static SoundSettings sounds() { return soundSettings; }
    public static ModuleManager modules() { return modules; }
    public static NotificationManager notifications() { return notifications; }
    public static HudManager hud() { return hud; }
    public static ConfigManager config() { return config; }
    public static ConfigStore configStore() { return configStore; }
    public static SpotifyService spotify() { return spotify; }

    private static final Object INIT_LOCK = new Object();
    private static volatile boolean initialized;

    /** Idempotent init for the Fabric entrypoint. */
    public static void ensureInitialized() {
        if (initialized) {
            return;
        }
        synchronized (INIT_LOCK) {
            if (initialized) {
                return;
            }
            new FerroeClient().onInitializeClient();
        }
    }

    @Override
    public void onInitializeClient() {
        if (initialized) {
            return;
        }
        synchronized (INIT_LOCK) {
            if (initialized) {
                return;
            }
            doInitialize();
            initialized = true;
        }
    }

    private void doInitialize() {
        themes = new ThemeManager();
        soundSettings = new SoundSettings();
        modules = new ModuleManager();
        spotify = new SpotifyService();
        notifications = new NotificationManager(themes, modules.hud);
        hud = new HudManager(modules, themes, notifications, spotify);
        config = new ConfigManager(modules, themes);
        config.addSection("hud", hud::toJson, json -> hud.fromJson(json.getAsJsonObject()));
        config.addSection("panels", ClickGuiScreen.state()::toJson, json -> ClickGuiScreen.state().fromJson(json.getAsJsonObject()));
        config.addSection("sounds", soundSettings::toJson, json -> soundSettings.fromJson(json.getAsJsonObject()));
        config.load();
        configStore = new ConfigStore(config);
        configStore.loadAll();
        UiSounds.init(soundSettings);
        modules.setOpenGuiAction(() -> {
            ClickGuiModule gui = modules.clickGui;
            if (gui != null) {
                gui.setEnabled(true);
            }
        });
        modules.setToggleListener((module, enabled) -> {
            if (!ConfigStore.applying && module.getCategory() != Category.CLIENT) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null && modules.hud.notifications.get()) {
                    notifications.push(module.getName(), enabled);
                    UiSounds.notification(enabled);
                }
            }
        });
        OverlayRenderer.init(hud, notifications);
        spotify.start();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            clearWorldCaches();
            reprimeScansIn = REPRIME_DELAY_TICKS;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clearWorldCaches());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Smart cull is vanilla's section occlusion culling. It walks
            // outwards from the section holding the camera, only stepping through
            // faces it can see through — so if the camera sits inside solid rock
            // it reaches almost nothing and the world collapses to a small blob.
            // That is the chunks-not-rendering bug, and it happens for any view
            // that can put the camera inside terrain, not just freecam: Free
            // Look's see-through-walls does it too by returning the full zoom
            // distance instead of pulling the camera in front of blocks.
            //
            // Off for all of those, on otherwise. It cannot simply stay off:
            // that leaves the renderer never culling a hidden section anywhere,
            // which at a high render distance is most of the frame budget spent
            // with no module even enabled.
            client.smartCull = !cameraMayBeInsideTerrain();
            if (modules.clickGui != null) {
                modules.clickGui.applyAppearance();
            }
            modules.onTick();
            if (reprimeScansIn > 0 && --reprimeScansIn == 0) {
                reprimeWorldScans(client);
            }
            pruneServerLightCache(client);
        });
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            FreecamModule freecam = modules.freecam;
            if (freecam != null && freecam.isActive()) {
                FreecamModule.reapplyBodyInput(client);
            }
            modules.onCombatTick();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            config.save();
            if (spotify != null) {
                spotify.stop();
            }
        });
        modules.clickGui.forceApplyAppearance();
    }

    /**
     * Whether any active view can place the camera inside a solid block, which
     * is what breaks vanilla's section occlusion culling. Every camera the client
     * detaches or pushes through terrain has to be listed here — anything missing
     * shows up as chunks failing to render while that view is in use.
     */
    private static boolean cameraMayBeInsideTerrain() {
        if (modules == null) {
            return false;
        }
        if (modules.freecam != null && modules.freecam.isActive()) {
            return true;
        }
        // Free Look only moves the camera through walls with its through-walls
        // option on; without it the camera is pulled in front of blocks as usual
        // and culling behaves, so there is no reason to pay for it.
        return modules.freeLook != null && modules.freeLook.seeThroughWalls();
    }

    /**
     * Keep the captured server-light cache bounded. Sus Chunk Finder widens the
     * kept radius to its own scan radius while it is running; otherwise a small
     * ring around the player is retained so enabling the module mid-session
     * still has light for nearby chunks.
     */
    private static void pruneServerLightCache(Minecraft client) {
        if (client.player == null || client.level == null) {
            return;
        }
        int radius = ServerLightCache.IDLE_KEEP_RADIUS;
        if (modules.susChunkFinder != null && modules.susChunkFinder.isEnabled()) {
            radius = Math.max(radius, modules.susChunkFinder.simulationDistance.getInt() + 2);
        }
        ServerLightCache.get().tickPrune(
                client.player.chunkPosition().x, client.player.chunkPosition().z, radius);
    }

    /** ~2s after joining, by which point the nearby chunks have loaded. */
    private static final int REPRIME_DELAY_TICKS = 40;

    /**
     * Kick every cached world scan again once the world is actually populated.
     * Storage ESP is absent here on purpose — it reads live block-entity data
     * every frame now, so it has nothing to re-prime.
     * Each of these has a kick path used on module enable; a fresh join needs
     * the same treatment, otherwise the caches stay empty until something else
     * happens to mark them dirty.
     */
    private static void reprimeWorldScans(Minecraft client) {
        if (modules == null || client.level == null || client.player == null) {
            return;
        }
        try {
            if (modules.blockEsp != null && modules.blockEsp.isEnabled()) {
                BlockEspRenderer.kick(modules.blockEsp);
            }
            if (modules.holeEsp != null && modules.holeEsp.isEnabled()) {
                HoleEspRenderer.forceScan(modules.holeEsp);
            }
        } catch (Throwable t) {
            LOGGER.warn("reprime after join failed: {}", t.toString());
        }
    }

    private static void clearWorldCaches() {
        if (modules == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (modules.freecam != null) {
            modules.freecam.resetForWorldChange(mc);
        }
        ServerLightCache.get().clear();
        if (modules.susChunkFinder != null) {
            modules.susChunkFinder.scanner.softReset();
        }
        if (modules.chunkFinder != null) {
            modules.chunkFinder.softReset();
        }
        SusChunkRenderer.reset();
        dev.ferroe.render.ChunkFinderRenderer.reset();
        HoleEspRenderer.clear();
        StorageEspRenderer.clear();
        BlockEspRenderer.clear();
        JumpCircleRenderer.clear();
        dev.ferroe.render.PistonFlashTracker.clear();
        TargetLock.clear();
        if (modules.netheriteFinder != null) {
            modules.netheriteFinder.clearFinds();
        }
    }
}
