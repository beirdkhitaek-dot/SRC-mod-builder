package dev.turbocraft.core;

import dev.turbocraft.config.TurboConfig;
import net.minecraft.client.Minecraft;

/**
 * Raises / lowers render distance one chunk at a time to hold a target FPS.
 * The player's own render distance is restored when leaving the world or closing the game.
 */
public final class AdaptiveRenderDistance {
	private static Integer base = null;
	private static int tickCounter = 0;
	private static int cooldownIntervals = 0;

	private AdaptiveRenderDistance() {
	}

	public static void onJoin(Minecraft mc) {
		base = mc.options.renderDistance().get();
		tickCounter = 0;
		cooldownIntervals = 0;
		FrameStats.consumeAverageFps();
	}

	public static void onLeave(Minecraft mc) {
		restore(mc);
	}

	/** Puts the player's original value back (if we changed it). */
	public static void restore(Minecraft mc) {
		if (base != null) {
			mc.options.renderDistance().set(base);
			base = null;
		}
	}

	/** Used by presets: the preset value becomes the new baseline. */
	public static void forgetBase() {
		base = null;
	}

	public static void tick(Minecraft mc) {
		TurboConfig cfg = TurboConfig.get();

		if (!cfg.enabled || !cfg.adaptiveRenderDistance) {
			restore(mc);
			tickCounter = 0;
			return;
		}
		if (mc.level == null || mc.screen != null) {
			tickCounter = 0;
			FrameStats.consumeAverageFps();
			return;
		}

		int current = mc.options.renderDistance().get();
		if (base == null) {
			base = current;
		}

		if (++tickCounter < cfg.adaptiveIntervalSeconds * 20) {
			return;
		}
		tickCounter = 0;

		double fps = FrameStats.consumeAverageFps();
		if (cooldownIntervals > 0) {
			cooldownIntervals--;
		}

		if (current > cfg.maxRenderDistance) {
			mc.options.renderDistance().set(cfg.maxRenderDistance);
		} else if (current < cfg.minRenderDistance) {
			mc.options.renderDistance().set(cfg.minRenderDistance);
		} else if (fps < cfg.targetFps * 0.90 && current > cfg.minRenderDistance) {
			mc.options.renderDistance().set(current - 1);
			cooldownIntervals = 3; // wait before growing again, avoids flip-flopping
		} else if (fps > cfg.targetFps * 1.15 && current < cfg.maxRenderDistance && cooldownIntervals == 0) {
			mc.options.renderDistance().set(current + 1);
		}
	}
}
