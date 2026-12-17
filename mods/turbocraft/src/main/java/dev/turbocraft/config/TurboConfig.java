package dev.turbocraft.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.turbocraft.TurboCraft;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * All user-facing settings. Stored as pretty JSON in {@code config/turbocraft.json}.
 * <p>
 * Backwards compatible with v1.0: no field was renamed or removed, v2 only adds fields. Fields that are
 * missing in an old file keep the default given by their initialiser. Values are clamped on load.
 */
public final class TurboConfig {
	public static final int CONFIG_VERSION = 2;
	public static final String[] PROFILE_IDS = {"overworld", "nether", "end", "combat"};

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Gson COMPACT = new Gson();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir();
	private static final Path FILE = DIR.resolve("turbocraft.json");
	private static final Path BACKUP = DIR.resolve("turbocraft.json.bak");
	public static final Path EXPORT_FILE = DIR.resolve("turbocraft-export.json");
	public static final Path IMPORT_FILE = DIR.resolve("turbocraft-import.json");
	private static TurboConfig instance = new TurboConfig();

	public int configVersion = CONFIG_VERSION;

	// ---- master switch (v1) ----
	public boolean enabled = true;

	// ---- entities (v1) ----
	public boolean entityCulling = true;
	/** Entities farther than this (in blocks) are not rendered. */
	public int entityCullDistance = 64;
	/** Dropped items are cheap to lose, so they get their own (shorter) distance. */
	public int itemCullDistance = 32;
	public boolean neverCullPlayers = true;
	/** Entity type ids that are never culled / never reduced, e.g. "minecraft:ender_dragon". */
	public List<String> entityCullWhitelist = new ArrayList<>(List.of(
		"minecraft:ender_dragon", "minecraft:wither", "minecraft:warden"));

	// ---- particles (v1) ----
	public boolean particleLimiter = true;
	/** Maximum number of new particles accepted per game tick (20 ticks = 1 second). */
	public int maxParticlesPerTick = 150;

	// ---- frame-time tuner (v1 "adaptive render distance" fields, now driven by frame time) ----
	/** Master toggle of the frame-time tuner (kept under its v1 name for compatibility). */
	public boolean adaptiveRenderDistance = true;
	/** Target frame rate; the tuner aims for 1000 / targetFps milliseconds per frame. */
	public int targetFps = 40;
	public int minRenderDistance = 5;
	public int maxRenderDistance = 12;
	/** Length of one measuring window in seconds (also the minimum time between two changes). */
	public int adaptiveIntervalSeconds = 6;
	public boolean tunerAdjustRenderDistance = true;
	public boolean tunerAdjustParticles = true;
	public boolean tunerAdjustEntityCull = true;

	// ---- profiler overlay (v2) ----
	public boolean profilerOverlay = false;
	/** How many entity / particle types the overlay lists. */
	public int profilerTopCount = 4;
	/** 0 = top left, 1 = top right. */
	public int profilerCorner = 0;

	// ---- block entity culling (v2) ----
	public boolean blockEntityCulling = true;
	/** Chests, signs, banners and beds farther than this (blocks) are not rendered. */
	public int blockEntityDistance = 48;
	/** Inside this distance block entities are never limited. */
	public int blockEntityNearDistance = 24;
	/** Between near distance and the hard distance at most this many are drawn per frame. */
	public int blockEntityFarBudget = 24;
	public boolean cullChests = true;
	public boolean cullSigns = true;
	public boolean cullBanners = true;
	public boolean cullBeds = true;

	// ---- entity level of detail (v2) ----
	public boolean entityLod = true;
	/** Living entities farther than this (blocks) get the reduced treatment. */
	public int entityLodDistance = 32;
	public boolean lodSkipNameTags = true;
	public boolean lodSkipShadows = true;
	public boolean lodSkipAnimations = true;
	public boolean lodAffectsPlayers = false;

	// ---- chunk rebuild throttling (v2) ----
	public boolean chunkThrottle = true;
	/** While throttling, at most this many chunk sections are queued for rebuild per frame. */
	public int chunkRebuildsPerFrame = 2;
	/** While throttling, at most this many finished chunk meshes are uploaded to the GPU per frame. */
	public int chunkUploadsPerFrame = 2;

	// ---- profiles (v2) ----
	public boolean profilesEnabled = true;
	/** Seconds after the last hit / attack during which the "combat" profile is active. */
	public int combatSeconds = 8;
	public Map<String, ProfileOverrides> profiles = defaultProfiles();

	// ---- heap monitor (v2) ----
	public boolean heapMonitor = true;
	public int heapWarnPercent = 85;
	public int heapFreePercent = 92;
	public boolean heapAutoFree = true;

	// ---- compatibility (v2) ----
	public boolean autoCompat = true;

	// ---- plugin settings (v2): "modid:setting" -> value as text ----
	public Map<String, String> pluginSettings = new LinkedHashMap<>();

	// ---- misc (v1) ----
	public boolean gcOnDisconnect = true;
	public boolean logCompat = true;

	public static TurboConfig get() {
		return instance;
	}

	public static Map<String, ProfileOverrides> defaultProfiles() {
		Map<String, ProfileOverrides> m = new LinkedHashMap<>();
		m.put("overworld", new ProfileOverrides());

		ProfileOverrides nether = new ProfileOverrides();
		nether.entityCullDistance = 48;
		nether.maxParticlesPerTick = 100;
		m.put("nether", nether);

		ProfileOverrides end = new ProfileOverrides();
		end.entityCullDistance = 80;
		end.maxParticlesPerTick = 100;
		m.put("end", end);

		ProfileOverrides combat = new ProfileOverrides();
		combat.entityCullDistance = 96;
		combat.maxParticlesPerTick = 120;
		combat.entityLodDistance = 48;
		combat.chunkThrottle = false;
		combat.tunerHold = true;
		m.put("combat", combat);
		return m;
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
		instance.configVersion = CONFIG_VERSION;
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

	// ---------------------------------------------------------------- import / export

	/** Compact one-line JSON, used for the clipboard. */
	public static String toExportString() {
		instance.sanitize();
		return COMPACT.toJson(instance);
	}

	/** Writes {@code config/turbocraft-export.json}. @return null on success, otherwise an error text. */
	public static String exportToFile() {
		instance.sanitize();
		try {
			Files.createDirectories(EXPORT_FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(EXPORT_FILE)) {
				GSON.toJson(instance, writer);
			}
			return null;
		} catch (IOException e) {
			return e.getMessage();
		}
	}

	/**
	 * Replaces the current settings with the given JSON text. The previous file is kept as
	 * {@code turbocraft.json.bak}. @return null on success, otherwise a short error text.
	 */
	public static String importFromString(String json) {
		if (json == null || json.isBlank()) {
			return "nothing to import (empty)";
		}
		try {
			JsonElement parsed = JsonParser.parseString(json.trim());
			if (!parsed.isJsonObject()) {
				return "not a TurboCraft config (expected a JSON object)";
			}
			TurboConfig loaded = GSON.fromJson(parsed, TurboConfig.class);
			if (loaded == null) {
				return "could not read the config";
			}
			if (Files.exists(FILE)) {
				Files.copy(FILE, BACKUP, StandardCopyOption.REPLACE_EXISTING);
			}
			loaded.configVersion = CONFIG_VERSION;
			instance = loaded;
			save();
			return null;
		} catch (Exception e) {
			return "invalid JSON: " + e.getMessage();
		}
	}

	/** @return null on success, otherwise an error text. */
	public static String importFromFile() {
		if (!Files.exists(IMPORT_FILE)) {
			return "file not found: " + IMPORT_FILE.getFileName();
		}
		try {
			return importFromString(Files.readString(IMPORT_FILE));
		} catch (IOException e) {
			return e.getMessage();
		}
	}

	// ---------------------------------------------------------------- helpers

	/** The overrides for a profile id, created on demand so the GUI can edit them. */
	public ProfileOverrides profile(String id) {
		return profiles.computeIfAbsent(id, k -> new ProfileOverrides());
	}

	private void sanitize() {
		entityCullDistance = clamp(entityCullDistance, 16, 256);
		itemCullDistance = clamp(itemCullDistance, 8, 128);
		maxParticlesPerTick = clamp(maxParticlesPerTick, 10, 2000);
		targetFps = clamp(targetFps, 20, 240);
		minRenderDistance = clamp(minRenderDistance, 2, 32);
		maxRenderDistance = clamp(maxRenderDistance, minRenderDistance, 32);
		adaptiveIntervalSeconds = clamp(adaptiveIntervalSeconds, 2, 60);
		profilerTopCount = clamp(profilerTopCount, 1, 8);
		profilerCorner = clamp(profilerCorner, 0, 1);
		blockEntityDistance = clamp(blockEntityDistance, 8, 128);
		blockEntityNearDistance = clamp(blockEntityNearDistance, 4, blockEntityDistance);
		blockEntityFarBudget = clamp(blockEntityFarBudget, 0, 512);
		entityLodDistance = clamp(entityLodDistance, 8, 128);
		chunkRebuildsPerFrame = clamp(chunkRebuildsPerFrame, 1, 32);
		chunkUploadsPerFrame = clamp(chunkUploadsPerFrame, 1, 32);
		combatSeconds = clamp(combatSeconds, 2, 60);
		heapWarnPercent = clamp(heapWarnPercent, 50, 98);
		heapFreePercent = clamp(heapFreePercent, heapWarnPercent, 99);
		if (entityCullWhitelist == null) {
			entityCullWhitelist = new ArrayList<>();
		}
		if (pluginSettings == null) {
			pluginSettings = new LinkedHashMap<>();
		}
		if (profiles == null) {
			profiles = defaultProfiles();
		}
		for (ProfileOverrides p : profiles.values()) {
			if (p != null) {
				p.sanitize();
			}
		}
		profiles.values().removeIf(p -> p == null);
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
