package dev.turbocraft.core;

import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.TurboConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.List;

/** Detects other performance mods and logs useful hints. TurboCraft never hard-depends on them. */
public final class ModCompat {
	private static final String[] KNOWN = {
		"sodium", "lithium", "iris", "ferritecore", "modernfix", "immediatelyfast", "entityculling", "moreculling"
	};

	private ModCompat() {
	}

	public static boolean isLoaded(String id) {
		return FabricLoader.getInstance().isModLoaded(id);
	}

	public static void logSummary() {
		if (!TurboConfig.get().logCompat) {
			return;
		}
		List<String> found = new ArrayList<>();
		for (String id : KNOWN) {
			if (isLoaded(id)) {
				found.add(id);
			}
		}
		TurboCraft.LOGGER.info("Detected performance mods: {}", found.isEmpty() ? "none" : String.join(", ", found));
		if (isLoaded("entityculling") && TurboConfig.get().entityCulling) {
			TurboCraft.LOGGER.info("Entity Culling mod is installed; TurboCraft's distance culling stacks with it. "
				+ "Disable one of them if you notice pop-in.");
		}
	}
}
