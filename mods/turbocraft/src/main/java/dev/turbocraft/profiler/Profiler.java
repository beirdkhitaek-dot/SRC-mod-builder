package dev.turbocraft.profiler;

import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.FrameTimer;
import dev.turbocraft.vanilla.Names;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Collects the numbers the profiler overlay shows. While the overlay is off every hook is a single boolean
 * check, so there is no measurable cost. Cost figures are CPU milliseconds spent on the render / tick thread:
 *  - entities: time spent building the draw commands of each entity type (per frame),
 *  - particles: the group tick time shared out over particle classes by how many of them are alive (estimate).
 */
public final class Profiler {
	public record Entry(String name, double ms, double count) {
	}

	private static volatile boolean overlayOn = false;

	// entity timing
	private static final long[] entityStarts = new long[8];
	private static int entityDepth = 0;
	private static Map<Object, long[]> entityCur = new HashMap<>();

	// particle timing
	private static long particleStart = 0;
	private static Map<Class<?>, double[]> particleCur = new HashMap<>();
	private static final Map<Class<?>, int[]> scratchCounts = new HashMap<>();

	// published (rolled every second)
	private static volatile List<Entry> topEntities = List.of();
	private static volatile List<Entry> topParticles = List.of();
	private static long windowStartNs = 0;
	private static long windowStartFrame = 0;
	private static int windowTicks = 0;

	private Profiler() {
	}

	public static boolean overlayOn() {
		return overlayOn;
	}

	public static void setOverlay(boolean on) {
		if (on && !overlayOn) {
			entityCur.clear();
			particleCur.clear();
			windowStartNs = System.nanoTime();
			windowStartFrame = FrameTimer.frameCounter;
			windowTicks = 0;
		}
		overlayOn = on;
	}

	public static List<Entry> topEntities() {
		return topEntities;
	}

	public static List<Entry> topParticles() {
		return topParticles;
	}

	// ---------------------------------------------------------------- entity hooks

	public static void entityBegin() {
		if (entityDepth < entityStarts.length) {
			entityStarts[entityDepth] = System.nanoTime();
		}
		entityDepth++;
	}

	public static void entityEnd(Object type) {
		if (--entityDepth < 0) {
			entityDepth = 0;
			return;
		}
		if (entityDepth >= entityStarts.length || type == null) {
			return;
		}
		long ns = System.nanoTime() - entityStarts[entityDepth];
		long[] acc = entityCur.computeIfAbsent(type, k -> new long[2]);
		acc[0] += ns;
		acc[1]++;
	}

	// ---------------------------------------------------------------- particle hooks

	public static void particleGroupBegin() {
		particleStart = System.nanoTime();
	}

	public static void particleGroupEnd(Collection<?> alive) {
		long ns = System.nanoTime() - particleStart;
		int total = alive.size();
		if (total == 0) {
			return;
		}
		scratchCounts.clear();
		for (Object p : alive) {
			scratchCounts.computeIfAbsent(p.getClass(), k -> new int[1])[0]++;
		}
		for (Map.Entry<Class<?>, int[]> e : scratchCounts.entrySet()) {
			double[] acc = particleCur.computeIfAbsent(e.getKey(), k -> new double[2]);
			acc[0] += (double) ns * e.getValue()[0] / total; // share of the group time
			acc[1] += e.getValue()[0];                       // alive particles, summed over group ticks
		}
	}

	// ---------------------------------------------------------------- once per tick

	public static void tick() {
		if (!overlayOn) {
			return;
		}
		windowTicks++;
		long now = System.nanoTime();
		if (now - windowStartNs < 1_000_000_000L) {
			return;
		}
		long frames = Math.max(1, FrameTimer.frameCounter - windowStartFrame);
		int ticks = Math.max(1, windowTicks);
		int top = TurboConfig.get().profilerTopCount;

		List<Entry> ents = new ArrayList<>();
		for (Map.Entry<Object, long[]> e : entityCur.entrySet()) {
			ents.add(new Entry(Names.entity(e.getKey()), e.getValue()[0] / 1_000_000.0 / frames,
				(double) e.getValue()[1] / frames));
		}
		ents.sort(Comparator.comparingDouble(Entry::ms).reversed());
		topEntities = new ArrayList<>(ents.subList(0, Math.min(top, ents.size())));

		List<Entry> parts = new ArrayList<>();
		for (Map.Entry<Class<?>, double[]> e : particleCur.entrySet()) {
			parts.add(new Entry(Names.particle(e.getKey()), e.getValue()[0] / 1_000_000.0 / ticks,
				e.getValue()[1] / ticks));
		}
		parts.sort(Comparator.comparingDouble(Entry::ms).reversed());
		topParticles = new ArrayList<>(parts.subList(0, Math.min(top, parts.size())));

		entityCur = new HashMap<>();
		particleCur = new HashMap<>();
		windowStartNs = now;
		windowStartFrame = FrameTimer.frameCounter;
		windowTicks = 0;
	}
}
