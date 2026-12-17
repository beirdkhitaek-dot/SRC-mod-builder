package dev.turbocraft.core;

import dev.turbocraft.config.ProfileOverrides;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.ModCompat.Feature;
import dev.turbocraft.profiler.Profiler;
import dev.turbocraft.vanilla.WorldAccess;

import java.util.function.Function;

/**
 * Turns config + active profile + tuner level + compat rules into the plain numbers and booleans the
 * mixins read on the hot path. Recomputed every client tick, so mixins only read static fields.
 */
public final class TurboRuntime {
	public static volatile boolean entityCullOn;
	public static volatile double entityCullSq;
	public static volatile double itemCullSq;
	public static volatile int entityCullBlocks;

	public static volatile boolean blockEntityCullOn;
	public static volatile double blockEntityFarSq;
	public static volatile double blockEntityNearSq;
	public static volatile int blockEntityFarBudget;

	public static volatile boolean lodOn;
	public static volatile double lodSq;
	public static volatile int lodBlocks;

	public static volatile boolean particleLimitOn;
	public static volatile int particleCap = 150;

	public static volatile boolean chunkThrottleOn;

	private TurboRuntime() {
	}

	/** Called from the game loop at the start of every frame. */
	public static void onFrame() {
		FrameTimer.onFrame();
		EntityCuller.newFrame();
		BlockEntityCuller.newFrame();
		EntityLod.newFrame();
		ChunkThrottle.newFrame();
	}

	/** Called at the end of every client tick. */
	public static void tick() {
		ProfileManager.tick();
		FrameTimeTuner.tick();
		HeapMonitor.tick();
		recompute();
		ChunkThrottle.tick();
		Profiler.tick();
	}

	public static void onJoin() {
		ProfileManager.reset();
		FrameTimeTuner.onJoin();
		recompute();
	}

	public static void onLeave() {
		FrameTimeTuner.restore();
		ProfileManager.reset();
		ChunkThrottle.reset();
		recompute();
	}

	private static int pick(ProfileOverrides p, Function<ProfileOverrides, Integer> field, int base) {
		if (p == null) {
			return base;
		}
		Integer v = field.apply(p);
		return v == null ? base : v;
	}

	public static void recompute() {
		TurboConfig c = TurboConfig.get();
		ProfileOverrides p = ProfileManager.active();
		boolean master = c.enabled;
		double entScale = FrameTimeTuner.entityScale();

		entityCullOn = master && c.entityCulling && !ModCompat.isOff(Feature.ENTITY_CULL);
		int ent = Math.max(16, (int) (pick(p, o -> o.entityCullDistance, c.entityCullDistance) * entScale));
		int item = Math.max(8, (int) (pick(p, o -> o.itemCullDistance, c.itemCullDistance) * entScale));
		entityCullBlocks = ent;
		entityCullSq = (double) ent * ent;
		itemCullSq = (double) item * item;

		blockEntityCullOn = master && c.blockEntityCulling && !ModCompat.isOff(Feature.BLOCK_ENTITY_CULL);
		int beFar = pick(p, o -> o.blockEntityDistance, c.blockEntityDistance);
		int beNear = Math.min(c.blockEntityNearDistance, beFar);
		blockEntityFarSq = (double) beFar * beFar;
		blockEntityNearSq = (double) beNear * beNear;
		blockEntityFarBudget = c.blockEntityFarBudget;

		lodOn = master && c.entityLod;
		int lod = Math.max(8, (int) (pick(p, o -> o.entityLodDistance, c.entityLodDistance) * entScale));
		lodBlocks = lod;
		lodSq = (double) lod * lod;

		particleLimitOn = master && c.particleLimiter;
		particleCap = Math.max(10, (int) (pick(p, o -> o.maxParticlesPerTick, c.maxParticlesPerTick)
			* FrameTimeTuner.particleScale()));

		boolean profileThrottle = p == null || p.chunkThrottle == null || p.chunkThrottle;
		chunkThrottleOn = master && c.chunkThrottle && profileThrottle && !ModCompat.isOff(Feature.CHUNK_THROTTLE);

		Profiler.setOverlay(c.profilerOverlay && WorldAccess.inWorld());
	}
}
