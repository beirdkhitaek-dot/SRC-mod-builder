package dev.turbocraft.core;

import dev.turbocraft.vanilla.OptionsAccess;

/** Applies the one-click video presets. The actual option access lives in {@link OptionsAccess}. */
public final class VideoTuner {
	private VideoTuner() {
	}

	public static void apply(Preset preset) {
		FrameTimeTuner.forgetBase();
		OptionsAccess.applyPreset(preset);
	}
}
