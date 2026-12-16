package dev.turbocraft.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.turbocraft.TurboCraft;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * All user-facing settings. Stored as pretty JSON in {@code config/turbocraft.json}.
 * Every field is public so the JSON file can be edited by hand; values are clamped on load.
 */
public final class TurboConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("turbocraft.json");
	private static TurboConfig instance = new TurboConfig();

	// ---- master switch ----
	public boolean enabled = true;

	// ---- entities ----
	public boolean entityCulling = true;
	/** Entities farther than this (in blocks) are not rendered. */
	public int entityCullDistance = 64;
	/** Dropped items are cheap to lose, so they get their own (shorter) distance. */
	public int itemCullDistance = 32;
	public boolean neverCullPlayers = true;
	/** Entity type ids that are never culled, e.g. "minecraft:ender_dragon". */
	public List<String> entityCullWhitelist = new ArrayList<>(List.of(
		"minecraft:ender_dragon", "minecraft:wither", "minecraft:warden"));

	// ---- particles ----
	public boolean particleLimiter = true;
	/** Maximum number of new particles accepted per game tick (20 ticks = 1 second). */
	public int maxParticlesPerTick = 150;

	// ---- adaptive render distance ----
	public boolean adaptiveRenderDistance = false;
	public int targetFps = 50;
	public int minRenderDistance = 5;
	public int maxRenderDistance = 12;
	/** Seconds between adjustments. */
	public int adaptiveIntervalSeconds = 6;

	// ---- misc ----
	public boolean gcOnDisconnect = true;
	public boolean logCompat = true;

	public static TurboConfig get() {
		return instance;
	}

	public static void load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				TurboConfig loaded = GSON.fromJson(reader, TurboConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception e) {
				TurboCraft.LOGGER.error("Could not read turbocraft.json, using defaults", e);
				instance = new TurboConfig();
			}
		}
		instance.sanitize();
		save(); // writes defaults / newly added fields back to disk
	}

	public static void save() {
		instance.sanitize();
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException e) {
			TurboCraft.LOGGER.error("Could not write turbocraft.json", e);
		}
	}

	public static void resetToDefaults() {
		instance = new TurboConfig();
		save();
	}

	private void sanitize() {
		entityCullDistance = clamp(entityCullDistance, 16, 256);
		itemCullDistance = clamp(itemCullDistance, 8, 128);
		maxParticlesPerTick = clamp(maxParticlesPerTick, 10, 2000);
		targetFps = clamp(targetFps, 20, 240);
		minRenderDistance = clamp(minRenderDistance, 2, 32);
		maxRenderDistance = clamp(maxRenderDistance, minRenderDistance, 32);
		adaptiveIntervalSeconds = clamp(adaptiveIntervalSeconds, 2, 60);
		if (entityCullWhitelist == null) {
			entityCullWhitelist = new ArrayList<>();
		}
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
