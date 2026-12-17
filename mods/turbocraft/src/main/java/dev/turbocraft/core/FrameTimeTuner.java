package dev.turbocraft.core;

import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.ProfileOverrides;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.vanilla.OptionsAccess;
import dev.turbocraft.vanilla.WorldAccess;

/**
 * Frame-time tuner. Measures how long frames really take and moves ONE shared quality level up or down;
 * that level lowers render distance, the particle cap and the entity cull distance together.
 *
 * Anti flip-flop design:
 *  - decisions are made once per measuring window (default 6 s), never more often;
 *  - the metric is 60% mean + 40% 90th percentile, so single hitches do not matter but sustained jank does;
 *  - degrade when the metric is 12% ABOVE the target, recover only when it is 28% BELOW it (dead band);
 *  - recovering needs 3 calm windows in a row, and is blocked for 3 windows after every degrade;
 *  - if a recovery is followed by a degrade within 2 windows the block time doubles (up to 8x);
 *  - nothing is measured while a screen is open / paused, or for 5 s after joining or changing dimension.
 */
public final class FrameTimeTuner {
	public static final int MAX_LEVEL = 8;
	private static final double DEGRADE_ABOVE = 1.12;
	private static final double RECOVER_BELOW = 0.72;
	private static final int CALM_WINDOWS_NEEDED = 3;
	private static final long GRACE_NS = 5_000_000_000L;

	private static int level = 0;
	private static Integer baseRd = null;
	private static int lastAppliedRd = -1;
	private static long windowStartNs = 0;
	private static long graceUntilNs = 0;
	private static long recoverBlockedUntilNs = 0;
	private static int calmWindows = 0;
	private static int backoff = 1;
	private static long windowIndex = 0;
	private static long lastRecoverWindow = -100;
	private static double lastMetric = 0;

	private FrameTimeTuner() {
	}

	// ---------------------------------------------------------------- values other classes read

	public static int level() {
		return level;
	}

	public static double lastMetricMs() {
		return lastMetric;
	}

	/** 1.0 at level 0, down to 0.3 at the maximum level. */
	public static double particleScale() {
		TurboConfig cfg = TurboConfig.get();
		if (!isActive() || !cfg.tunerAdjustParticles) {
			return 1.0;
		}
		return Math.max(0.3, 1.0 - 0.1 * level);
	}

	/** 1.0 at level 0, down to 0.5 at level 7+. */
	public static double entityScale() {
		TurboConfig cfg = TurboConfig.get();
		if (!isActive() || !cfg.tunerAdjustEntityCull) {
			return 1.0;
		}
		return Math.max(0.5, 1.0 - 0.07 * level);
	}

	public static boolean isActive() {
		TurboConfig cfg = TurboConfig.get();
		return cfg.enabled && cfg.adaptiveRenderDistance;
	}

	public static double targetMs() {
		TurboConfig cfg = TurboConfig.get();
		ProfileOverrides p = ProfileManager.active();
		int fps = p != null && p.targetFps != null ? p.targetFps : cfg.targetFps;
		return 1000.0 / Math.max(1, fps);
	}

	// ---------------------------------------------------------------- lifecycle

	/** Call when the player joins a world or changes dimension. */
	public static void noteWorldChange() {
		graceUntilNs = System.nanoTime() + GRACE_NS;
		windowStartNs = graceUntilNs;
	}

	public static void onJoin() {
		baseRd = null;
		lastAppliedRd = -1;
		level = 0;
		calmWindows = 0;
		backoff = 1;
		FrameTimer.reset();
		noteWorldChange();
	}

	/** Puts the player's own render distance back and clears the level. */
	public static void restore() {
		try {
			if (baseRd != null && lastAppliedRd != -1 && OptionsAccess.renderDistance() == lastAppliedRd) {
				OptionsAccess.setRenderDistance(baseRd);
			}
		} catch (Throwable t) {
			TurboCraft.LOGGER.warn("Could not restore render distance", t);
		}
		baseRd = null;
		lastAppliedRd = -1;
		level = 0;
		calmWindows = 0;
		backoff = 1;
	}

	/** Forget the remembered render distance (a preset or the player changed it on purpose). */
	public static void forgetBase() {
		baseRd = null;
		lastAppliedRd = -1;
		level = 0;
		calmWindows = 0;
	}

	public static void resetLevel() {
		restore();
		noteWorldChange();
	}

	// ---------------------------------------------------------------- per tick

	public static void tick() {
		TurboConfig cfg = TurboConfig.get();
		if (!isActive()) {
			if (level != 0 || baseRd != null) {
				restore();
			}
			return;
		}
		if (!WorldAccess.inWorld()) {
			return;
		}
		long now = System.nanoTime();

		// detect that the player changed the render distance by hand
		if (baseRd != null && lastAppliedRd != -1) {
			int current = OptionsAccess.renderDistance();
			if (current != lastAppliedRd) {
				baseRd = current;
				lastAppliedRd = current;
			}
		}

		if (WorldAccess.frameTimesMeaningless() || now < graceUntilNs) {
			windowStartNs = now; // restart the window, nothing counted
			return;
		}
		long intervalNs = cfg.adaptiveIntervalSeconds * 1_000_000_000L;
		if (now - windowStartNs < intervalNs) {
			return;
		}

		FrameTimer.Stats stats = FrameTimer.statsSince(windowStartNs);
		windowStartNs = now;
		windowIndex++;
		if (stats.count() < 20) {
			return; // too little data to decide
		}

		double target = targetMs();
		double metric = 0.6 * stats.mean() + 0.4 * stats.p90();
		lastMetric = metric;
		boolean pressure = HeapMonitor.pressure();

		ProfileOverrides p = ProfileManager.active();
		boolean hold = p != null && Boolean.TRUE.equals(p.tunerHold);
		if (hold && !pressure) {
			calmWindows = 0;
			return; // e.g. combat: keep things steady
		}

		if (metric > target * DEGRADE_ABOVE || pressure) {
			calmWindows = 0;
			if (level < MAX_LEVEL) {
				level++;
				if (windowIndex - lastRecoverWindow <= 2) {
					backoff = Math.min(8, backoff * 2);
				}
				recoverBlockedUntilNs = now + backoff * CALM_WINDOWS_NEEDED * intervalNs;
				applyRenderDistance();
			}
		} else if (metric < target * RECOVER_BELOW && now >= recoverBlockedUntilNs) {
			if (++calmWindows >= CALM_WINDOWS_NEEDED) {
				calmWindows = 0;
				if (level > 0) {
					level--;
					lastRecoverWindow = windowIndex;
					applyRenderDistance();
				}
			}
		} else {
			calmWindows = 0;
			if (metric < target) {
				// stable and comfortable for a long time: forget old backoff slowly
				if (windowIndex - lastRecoverWindow > 12) {
					backoff = 1;
				}
			}
		}
	}

	private static void applyRenderDistance() {
		TurboConfig cfg = TurboConfig.get();
		if (!cfg.tunerAdjustRenderDistance) {
			return;
		}
		try {
			int current = OptionsAccess.renderDistance();
			if (baseRd == null) {
				baseRd = current;
			}
			ProfileOverrides p = ProfileManager.active();
			int maxRd = p != null && p.maxRenderDistance != null ? p.maxRenderDistance : cfg.maxRenderDistance;
			int ceiling = Math.min(baseRd, maxRd); // never go above what the player chose
			int floor = Math.min(cfg.minRenderDistance, ceiling);
			int wanted = Math.max(floor, ceiling - level);
			if (wanted != current) {
				OptionsAccess.setRenderDistance(wanted);
			}
			lastAppliedRd = wanted;
		} catch (Throwable t) {
			TurboCraft.LOGGER.warn("Could not change render distance", t);
		}
	}
}
