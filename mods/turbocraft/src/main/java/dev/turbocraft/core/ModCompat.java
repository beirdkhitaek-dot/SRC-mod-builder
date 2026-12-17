package dev.turbocraft.core;

import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.TurboConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Detects other performance mods and switches off TurboCraft features that would overlap with them.
 * TurboCraft never hard-depends on any of these mods. The rules are deliberately conservative
 * (they were NOT verified against the internals of those mods) and can all be bypassed with the
 * "Auto-compat" toggle.
 */
public final class ModCompat {
	/** Features that auto-compat is able to switch off. */
	public enum Feature {
		ENTITY_CULL("Entity culling"),
		BLOCK_ENTITY_CULL("Block entity culling"),
		CHUNK_THROTTLE("Chunk rebuild throttling"),
		HEAP_AUTOFREE("Automatic memory freeing");

		public final String label;

		Feature(String label) {
			this.label = label;
		}
	}

	private record Rule(String modId, String name, Feature[] disables, String reason) {
	}

	private static final Rule[] RULES = {
		new Rule("sodium", "Sodium", new Feature[]{Feature.CHUNK_THROTTLE},
			"Sodium replaces vanilla chunk meshing and uploading, which is what the throttle hooks into"),
		new Rule("entityculling", "Entity Culling", new Feature[]{Feature.ENTITY_CULL, Feature.BLOCK_ENTITY_CULL},
			"Entity Culling already skips hidden and distant entities and block entities"),
		new Rule("modernfix", "ModernFix", new Feature[]{Feature.HEAP_AUTOFREE},
			"ModernFix manages its own caches; a forced garbage collection can flush them and cause reload hitches"),
		new Rule("iris", "Iris", new Feature[0],
			"shader pipeline only, no overlap (the frame-time tuner simply sees the slower frames)"),
		new Rule("lithium", "Lithium", new Feature[0],
			"game-logic optimisations, no client rendering overlap"),
	};

	private static final String[] ALSO_REPORTED = {"ferritecore", "immediatelyfast", "moreculling"};

	private static final Map<Feature, String> forcedOff = new EnumMap<>(Feature.class);
	private static final List<String> detectedLines = new ArrayList<>();

	private ModCompat() {
	}

	public static boolean isLoaded(String id) {
		return FabricLoader.getInstance().isModLoaded(id);
	}

	/** Scans the installed mods. Call once at start-up. */
	public static void init() {
		forcedOff.clear();
		detectedLines.clear();
		for (Rule r : RULES) {
			if (!isLoaded(r.modId)) {
				continue;
			}
			if (r.disables.length == 0) {
				detectedLines.add(r.name + ": nothing to switch off (" + r.reason + ")");
			}
			for (Feature f : r.disables) {
				forcedOff.putIfAbsent(f, r.name);
				detectedLines.add(r.name + ": " + f.label + " off (" + r.reason + ")");
			}
		}
		for (String id : ALSO_REPORTED) {
			if (isLoaded(id)) {
				detectedLines.add(id + ": detected, no overlap");
			}
		}
	}

	/** True if auto-compat is on and another mod already does this feature's job. */
	public static boolean isOff(Feature f) {
		return TurboConfig.get().autoCompat && forcedOff.containsKey(f);
	}

	/** Name of the mod that caused the feature to be switched off, or null. */
	public static String offBecauseOf(Feature f) {
		return isOff(f) ? forcedOff.get(f) : null;
	}

	/** One human readable line per detected mod. */
	public static List<String> summaryLines() {
		return detectedLines;
	}

	public static void logSummary() {
		if (!TurboConfig.get().logCompat) {
			return;
		}
		if (detectedLines.isEmpty()) {
			TurboCraft.LOGGER.info("Compatibility: no overlapping performance mods detected.");
			return;
		}
		for (String line : detectedLines) {
			TurboCraft.LOGGER.info("Compatibility: {}{}", line,
				TurboConfig.get().autoCompat ? "" : " [auto-compat is OFF, nothing was switched off]");
		}
	}
}
