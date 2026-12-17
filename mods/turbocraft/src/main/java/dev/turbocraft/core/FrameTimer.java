package dev.turbocraft.core;

import java.util.Arrays;

/**
 * Records how long every frame takes (time between two consecutive game loop iterations).
 * Only touched from the render thread, so no locking is needed.
 */
public final class FrameTimer {
	private static final int CAP = 512;
	private static final float[] ms = new float[CAP];
	private static final long[] at = new long[CAP];
	private static final float[] scratch = new float[CAP];
	private static int head = 0;
	private static int size = 0;
	private static long lastNs = 0;
	private static double ema = 0;
	public static long frameCounter = 0;

	public record Stats(double mean, double p90, double max, int count) {
	}

	private FrameTimer() {
	}

	public static void onFrame() {
		long now = System.nanoTime();
		frameCounter++;
		if (lastNs != 0) {
			double d = (now - lastNs) / 1_000_000.0;
			// ignore pauses (alt-tab, long loading stalls); they say nothing about steady-state speed
			if (d > 0 && d < 1000.0) {
				ms[head] = (float) d;
				at[head] = now;
				head = (head + 1) % CAP;
				if (size < CAP) {
					size++;
				}
				ema = ema == 0 ? d : ema + (d - ema) * 0.05;
			}
		}
		lastNs = now;
	}

	public static void reset() {
		size = 0;
		head = 0;
		lastNs = 0;
		ema = 0;
	}

	/** Smoothed frame time in milliseconds (0 if nothing was measured yet). */
	public static double emaMs() {
		return ema;
	}

	public static double fps() {
		return ema > 0 ? 1000.0 / ema : 0;
	}

	/** Mean / 90th percentile / max over all frames that ended after {@code sinceNs}. */
	public static Stats statsSince(long sinceNs) {
		int n = 0;
		double sum = 0;
		double max = 0;
		for (int i = 0; i < size; i++) {
			int idx = (head - 1 - i + CAP) % CAP;
			if (at[idx] < sinceNs) {
				break;
			}
			float v = ms[idx];
			scratch[n++] = v;
			sum += v;
			if (v > max) {
				max = v;
			}
		}
		if (n == 0) {
			return new Stats(0, 0, 0, 0);
		}
		Arrays.sort(scratch, 0, n);
		double p90 = scratch[Math.min(n - 1, (int) Math.floor(n * 0.9))];
		return new Stats(sum / n, p90, max, n);
	}

	/** Copies the last {@code n} frame times (oldest first) into {@code out}. @return how many were copied. */
	public static int recent(int n, float[] out) {
		int count = Math.min(Math.min(n, size), out.length);
		for (int i = 0; i < count; i++) {
			int idx = (head - count + i + CAP * 2) % CAP;
			out[i] = ms[idx];
		}
		return count;
	}
}
