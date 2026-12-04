package com.catnations.laghelper;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Lag Helper: warns, then clears dropped items and XP orbs on a timer.
 *
 * Deliberately ONLY removes ItemEntity and ExperienceOrb. It never touches
 * PrimedTnt, FallingBlockEntity, mobs, projectiles or anything else, so
 * TNT cannons / orbital strike cannons behave exactly like vanilla.
 */
public class LagHelper implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("laghelper");

    // config (laghelper.properties in the config folder)
    private int clearIntervalSeconds = 300;
    private int[] warnAtSeconds = {30, 10, 5};
    private boolean clearXpOrbs = true;

    private int ticksLeft;

    @Override
    public void onInitialize() {
        loadConfig();
        ticksLeft = clearIntervalSeconds * 20;
        ServerTickEvents.END_SERVER_TICK.register(this::onTick);
        LOGGER.info("Lag Helper loaded: clearing items every {}s", clearIntervalSeconds);
    }

    private void onTick(MinecraftServer server) {
        ticksLeft--;

        if (ticksLeft > 0 && ticksLeft % 20 == 0) {
            int secondsLeft = ticksLeft / 20;
            for (int w : warnAtSeconds) {
                if (w == secondsLeft) {
                    broadcast(server, "Clearing dropped items in " + secondsLeft + " seconds. Pick up what you need!");
                    break;
                }
            }
        }

        if (ticksLeft <= 0) {
            int removed = clearDrops(server);
            broadcast(server, "Cleared " + removed + " dropped items.");
            ticksLeft = clearIntervalSeconds * 20;
        }
    }

    private int clearDrops(MinecraftServer server) {
        int removed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            List<Entity> toRemove = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof ItemEntity || (clearXpOrbs && e instanceof ExperienceOrb)) {
                    toRemove.add(e);
                }
            }
            for (Entity e : toRemove) {
                e.discard();
                removed++;
            }
        }
        return removed;
    }

    private void broadcast(MinecraftServer server, String msg) {
        server.getPlayerList().broadcastSystemMessage(Component.literal("[LagHelper] " + msg), false);
    }

    private void loadConfig() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("laghelper.properties");
        Properties p = new Properties();
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
            } catch (IOException e) {
                LOGGER.warn("Could not read config, using defaults", e);
            }
        } else {
            p.setProperty("clearIntervalSeconds", "300");
            p.setProperty("warnAtSeconds", "30,10,5");
            p.setProperty("clearXpOrbs", "true");
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "Lag Helper config");
            } catch (IOException e) {
                LOGGER.warn("Could not write default config", e);
            }
        }
        try {
            clearIntervalSeconds = Math.max(10, Integer.parseInt(p.getProperty("clearIntervalSeconds", "300").trim()));
            clearXpOrbs = Boolean.parseBoolean(p.getProperty("clearXpOrbs", "true").trim());
            String[] parts = p.getProperty("warnAtSeconds", "30,10,5").split(",");
            warnAtSeconds = new int[parts.length];
            for (int i = 0; i < parts.length; i++) warnAtSeconds[i] = Integer.parseInt(parts[i].trim());
        } catch (NumberFormatException e) {
            LOGGER.warn("Bad config value, using defaults", e);
        }
    }
}
