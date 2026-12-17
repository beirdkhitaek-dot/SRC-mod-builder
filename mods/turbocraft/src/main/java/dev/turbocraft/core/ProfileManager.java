package dev.turbocraft.core;

import dev.turbocraft.config.ProfileOverrides;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.vanilla.WorldAccess;

/** Chooses the active per-dimension / per-situation profile. */
public final class ProfileManager {
	private static long lastCombatNs = 0;
	private static String activeId = null;
	private static ProfileOverrides active = null;
	private static String lastDimension = "other";
	/** Set by /turbocraft profile <id>; null = automatic. */
	private static String forcedId = null;

	private ProfileManager() {
	}

	public static void noteCombat() {
		lastCombatNs = System.nanoTime();
	}

	public static boolean inCombat() {
		return lastCombatNs != 0
			&& System.nanoTime() - lastCombatNs < TurboConfig.get().combatSeconds * 1_000_000_000L;
	}

	public static void setForced(String id) {
		forcedId = id;
	}

	public static String forced() {
		return forcedId;
	}

	/** Id of the active profile ("overworld", "nether", "end", "combat") or null if none applies. */
	public static String activeId() {
		return activeId;
	}

	public static ProfileOverrides active() {
		return active;
	}

	public static void tick() {
		TurboConfig cfg = TurboConfig.get();
		if (!cfg.profilesEnabled || !WorldAccess.inWorld()) {
			activeId = null;
			active = null;
			return;
		}
		if (WorldAccess.playerRecentlyHurt()) {
			noteCombat();
		}
		String dim = WorldAccess.dimensionId();
		if (!dim.equals(lastDimension)) {
			lastDimension = dim;
			FrameTimeTuner.noteWorldChange();
		}
		String id;
		if (forcedId != null) {
			id = forcedId;
		} else if (inCombat()) {
			id = "combat";
		} else if (dim.equals("other")) {
			id = null;
		} else {
			id = dim;
		}
		activeId = id;
		active = id == null ? null : cfg.profiles.get(id);
	}

	public static void reset() {
		activeId = null;
		active = null;
		lastCombatNs = 0;
		lastDimension = "other";
	}
}
