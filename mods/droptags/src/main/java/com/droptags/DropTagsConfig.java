package com.droptags;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Simple properties-file config shared by the mod and the Mod Menu screen. */
public final class DropTagsConfig {
    public static boolean enabled = true;
    public static double maxDistance = 16.0;
    public static boolean showCount = true;
    public static boolean colorByRarity = true;
    public static int minCount = 1;
    /** Comma-separated name fragments. Empty = show every dropped item. */
    public static String filter = "";

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("droptags.properties");
    }

    public static void load() {
        Properties p = new Properties();
        if (Files.exists(path())) {
            try (InputStream in = Files.newInputStream(path())) {
                p.load(in);
            } catch (IOException e) {
                DropTags.LOGGER.warn("Could not read config, using defaults", e);
            }
        }
        try {
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true").trim());
            maxDistance = Math.max(2, Math.min(64, Double.parseDouble(p.getProperty("maxDistance", "16").trim())));
            showCount = Boolean.parseBoolean(p.getProperty("showCount", "true").trim());
            colorByRarity = Boolean.parseBoolean(p.getProperty("colorByRarity", "true").trim());
            minCount = Math.max(1, Integer.parseInt(p.getProperty("minCount", "1").trim()));
            filter = p.getProperty("filter", "").trim();
        } catch (NumberFormatException e) {
            DropTags.LOGGER.warn("Bad config value, using defaults", e);
        }
        save();
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled));
        p.setProperty("maxDistance", Double.toString(maxDistance));
        p.setProperty("showCount", Boolean.toString(showCount));
        p.setProperty("colorByRarity", Boolean.toString(colorByRarity));
        p.setProperty("minCount", Integer.toString(minCount));
        p.setProperty("filter", filter);
        try (OutputStream out = Files.newOutputStream(path())) {
            p.store(out, "dropTags config");
        } catch (IOException e) {
            DropTags.LOGGER.warn("Could not write config", e);
        }
    }

    private DropTagsConfig() {}
}
