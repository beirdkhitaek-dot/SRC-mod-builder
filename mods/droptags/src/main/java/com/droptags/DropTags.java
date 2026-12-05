package com.droptags;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * dropTags: shows "<item name> xN" above dropped items.
 *
 * How it works: each client tick, nearby ItemEntity objects get a LOCAL custom name
 * (client-side only, never sent to the server). The vanilla renderer already draws
 * custom-name tags, so no custom rendering code is needed. Only dropped items are touched.
 * It uses data the game already gives the client, so there is no unfair advantage.
 */
public class DropTags implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("droptags");

    private boolean enabled = true;
    private double maxDistance = 16.0;
    private boolean showCount = true;
    private int minCount = 1;

    /** Items we tagged, by entity id, so we can clear tags we added. */
    private final Map<Integer, ItemEntity> tagged = new HashMap<>();

    @Override
    public void onInitializeClient() {
        loadConfig();
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(Minecraft client) {
        if (client.level == null || client.player == null) {
            tagged.clear();
            return;
        }

        // Tag or update nearby dropped items.
        for (Entity e : client.level.entitiesForRendering()) {
            if (!(e instanceof ItemEntity item) || item.isRemoved()) continue;

            ItemStack stack = item.getItem();
            boolean inRange = enabled
                    && item.distanceTo(client.player) <= maxDistance
                    && stack.getCount() >= minCount;

            if (inRange) {
                String label = stack.getHoverName().getString();
                if (showCount && stack.getCount() > 1) label += " x" + stack.getCount();

                Component current = item.getCustomName();
                if (current == null || !current.getString().equals(label)) {
                    item.setCustomName(Component.literal(label));
                }
                item.setCustomNameVisible(true);
                tagged.put(item.getId(), item);
            } else if (tagged.remove(item.getId()) != null) {
                clear(item);
            }
        }

        // Clean up items that disappeared or were picked up.
        tagged.values().removeIf(Entity::isRemoved);
    }

    private void clear(ItemEntity item) {
        item.setCustomName(null);
        item.setCustomNameVisible(false);
    }

    private void loadConfig() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("droptags.properties");
        Properties p = new Properties();
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
            } catch (IOException e) {
                LOGGER.warn("Could not read config, using defaults", e);
            }
        } else {
            p.setProperty("enabled", "true");
            p.setProperty("maxDistance", "16");
            p.setProperty("showCount", "true");
            p.setProperty("minCount", "1");
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "dropTags config");
            } catch (IOException e) {
                LOGGER.warn("Could not write default config", e);
            }
        }
        try {
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true").trim());
            maxDistance = Double.parseDouble(p.getProperty("maxDistance", "16").trim());
            showCount = Boolean.parseBoolean(p.getProperty("showCount", "true").trim());
            minCount = Integer.parseInt(p.getProperty("minCount", "1").trim());
        } catch (NumberFormatException e) {
            LOGGER.warn("Bad config value, using defaults", e);
        }
    }
}
