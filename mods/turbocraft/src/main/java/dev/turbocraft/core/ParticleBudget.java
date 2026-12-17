package dev.turbocraft.core;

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
		if (!TurboRuntime.particleLimitOn) {
			return true;
		}
		if (++usedThisTick > TurboRuntime.particleCap) {
			blockedTotal++;
			return false;
		}
		return true;
	}
}
