package dev.turbocraft.core;

import dev.turbocraft.config.TurboConfig;

/** Caps how many new particles the client accepts per tick. */
public final class ParticleBudget {
	private static int usedThisTick = 0;
	public static long blockedTotal = 0;

	private ParticleBudget() {
	}

	public static void resetTick() {
		usedThisTick = 0;
	}

	/** @return true if the particle may be added. */
	public static boolean tryConsume() {
		TurboConfig cfg = TurboConfig.get();
		if (!cfg.enabled || !cfg.particleLimiter) {
			return true;
		}
		if (++usedThisTick > cfg.maxParticlesPerTick) {
			blockedTotal++;
			return false;
		}
		return true;
	}
}
