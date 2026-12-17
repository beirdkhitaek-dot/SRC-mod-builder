package dev.turbocraft.core;

import dev.turbocraft.config.TurboConfig;

/**
 * Removes chunk-loading stutter by rationing chunk work per frame, but only while the game is already
 * running slower than the target (with a dead band so it does not toggle every frame):
 *  - at most N sections are queued for rebuilding per frame (the rest stay dirty and are queued next frame),
 *  - at most M finished meshes are uploaded to the GPU per frame (the rest wait in vanilla's queue).
 * Changes caused by the player (block break / place) use vanilla's synchronous path and are not delayed.
 */
public final class ChunkThrottle {
	private static boolean active = false;
	private static int rebuildsThisFrame = 0;
	private static int uploadsThisFrame = 0;
	/** The section whose rebuild we just postponed; its "not dirty" mark must be skipped as well. */
	private static Object deferredSection = null;
	public static long deferredTotal = 0;
	public static int deferredThisFrame = 0;
	public static int deferredLastFrame = 0;

	private ChunkThrottle() {
	}

	public static boolean isActive() {
		return active;
	}

	public static void newFrame() {
		rebuildsThisFrame = 0;
		uploadsThisFrame = 0;
		deferredSection = null;
		deferredLastFrame = deferredThisFrame;
		deferredThisFrame = 0;
	}

	public static void reset() {
		active = false;
		deferredSection = null;
	}

	/** Decides once per tick whether to throttle (hysteresis: on above target, off below 85% of it). */
	public static void tick() {
		if (!TurboRuntime.chunkThrottleOn) {
			active = false;
			return;
		}
		double ema = FrameTimer.emaMs();
		double target = FrameTimeTuner.targetMs();
		if (ema <= 0) {
			return;
		}
		if (!active && ema > target) {
			active = true;
		} else if (active && ema < target * 0.85) {
			active = false;
		}
	}

	/**
	 * Called before vanilla queues a section rebuild.
	 * @return true to postpone it (the section is then kept dirty).
	 */
	public static boolean deferRebuild(Object section) {
		if (!active || !TurboRuntime.chunkThrottleOn) {
			return false;
		}
		if (++rebuildsThisFrame > TurboConfig.get().chunkRebuildsPerFrame) {
			deferredSection = section;
			deferredTotal++;
			deferredThisFrame++;
			return true;
		}
		return false;
	}

	/** Called before vanilla marks a section clean. @return true to keep it dirty (its rebuild was postponed). */
	public static boolean keepDirty(Object section) {
		if (deferredSection != null && deferredSection == section) {
			deferredSection = null;
			return true;
		}
		return false;
	}

	/** Called before vanilla takes the next finished mesh from the upload queue. @return true to stop uploading. */
	public static boolean uploadLimitReached() {
		if (!active || !TurboRuntime.chunkThrottleOn) {
			return false;
		}
		return ++uploadsThisFrame > TurboConfig.get().chunkUploadsPerFrame;
	}
}
