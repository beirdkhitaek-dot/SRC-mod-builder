package dev.turbocraft.core;

import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.ModCompat.Feature;
import dev.turbocraft.vanilla.WorldAccess;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;

/**
 * Watches the Java heap. Warns before memory runs out, frees memory (garbage collection) at a critical level,
 * and tells the frame-time tuner when memory is tight so it lowers quality instead of letting the game stall.
 */
public final class HeapMonitor {
	private static final long WARN_COOLDOWN_NS = 120_000_000_000L;
	private static final long FREE_COOLDOWN_NS = 30_000_000_000L;

	public static volatile double usedPercent = 0;
	public static volatile double livePercent = 0;
	public static volatile long usedMb = 0;
	public static volatile long maxMb = 0;
	private static volatile boolean pressure = false;

	private static int tickCounter = 0;
	private static int highSamples = 0;
	private static long lastWarnNs = 0;
	private static long lastFreeNs = 0;
	private static long freeCooldownNs = FREE_COOLDOWN_NS;
	private static double usedBeforeFree = 0;

	private HeapMonitor() {
	}

	public static boolean pressure() {
		return pressure;
	}

	/** Every 2 seconds (40 ticks). */
	public static void tick() {
		if (++tickCounter < 40) {
			return;
		}
		tickCounter = 0;
		sample();
		TurboConfig cfg = TurboConfig.get();
		if (!cfg.enabled || !cfg.heapMonitor) {
			pressure = false;
			highSamples = 0;
			return;
		}
		long now = System.nanoTime();

		// critical: free memory (only meaningful if a good part of the heap is garbage)
		if (cfg.heapAutoFree && !ModCompat.isOff(Feature.HEAP_AUTOFREE)
			&& usedPercent >= cfg.heapFreePercent && now - lastFreeNs > freeCooldownNs) {
			if (lastFreeNs != 0 && usedPercent > usedBeforeFree - 5) {
				freeCooldownNs = Math.min(freeCooldownNs * 2, 240_000_000_000L); // last one did not help, back off
			} else {
				freeCooldownNs = FREE_COOLDOWN_NS;
			}
			freeNow();
		}

		double warnAt = cfg.heapWarnPercent;
		double measure = livePercent;
		double threshold = pressure ? warnAt - 8 : warnAt; // dead band
		if (measure >= threshold) {
			highSamples++;
		} else {
			highSamples = 0;
			pressure = false;
		}
		if (highSamples >= 2) {
			pressure = true;
			if (now - lastWarnNs > WARN_COOLDOWN_NS && WorldAccess.inWorld()) {
				lastWarnNs = now;
				WorldAccess.overlayMessage(String.format("[TurboCraft] Low memory: %d%% of %d MB used. "
					+ "Lowering quality; close other apps or give the game more RAM.", Math.round(measure), maxMb));
			}
		}
	}

	private static void sample() {
		Runtime rt = Runtime.getRuntime();
		long max = rt.maxMemory();
		long used = rt.totalMemory() - rt.freeMemory();
		usedMb = used / (1024 * 1024);
		maxMb = max / (1024 * 1024);
		usedPercent = max > 0 ? 100.0 * used / max : 0;
		double live = -1;
		try {
			live = Pools.livePercent(max);
		} catch (Throwable t) {
			// java.management may be missing on stripped runtimes: fall back to plain usage
		}
		livePercent = live >= 0 ? live : usedPercent;
	}

	/** Runs a garbage collection on a background thread. Also used by /turbocraft heap free. */
	public static void freeNow() {
		lastFreeNs = System.nanoTime();
		usedBeforeFree = usedPercent;
		Thread t = new Thread(System::gc, "TurboCraft-GC");
		t.setDaemon(true);
		t.start();
		TurboCraft.LOGGER.info("Heap at {}%: requested garbage collection", Math.round(usedPercent));
	}

	/** Isolated so a missing java.management module only fails inside the try/catch above. */
	private static final class Pools {
		static double livePercent(long max) {
			long sum = 0;
			boolean any = false;
			for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
				if (pool.getType() == MemoryType.HEAP) {
					MemoryUsage u = pool.getCollectionUsage();
					if (u != null) {
						sum += u.getUsed();
						any = true;
					}
				}
			}
			return any && max > 0 ? 100.0 * sum / max : -1;
		}
	}
}
