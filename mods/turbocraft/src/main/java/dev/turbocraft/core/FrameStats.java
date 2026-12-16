package dev.turbocraft.core;

/** Counts rendered frames so the adaptive controller can measure real average FPS. */
public final class FrameStats {
	private static long windowStartNs = System.nanoTime();
	private static int frames = 0;

	private FrameStats() {
	}

	/** Called once per frame from {@code MinecraftMixin}. */
	public static void onFrame() {
		frames++;
	}

	/** Average FPS since the last call, then starts a new window. */
	public static double consumeAverageFps() {
		long now = System.nanoTime();
		double seconds = (now - windowStartNs) / 1_000_000_000.0;
		double fps = seconds > 0.001 ? frames / seconds : 0;
		windowStartNs = now;
		frames = 0;
		return fps;
	}
}
