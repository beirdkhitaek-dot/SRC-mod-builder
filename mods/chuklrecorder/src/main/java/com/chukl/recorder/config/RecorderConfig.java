package com.chukl.recorder.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saved to config/chuklrecorder.json. Few options, plain names, safe defaults. */
public final class RecorderConfig {
    public enum Quality {
        LOW("Low", 55), GOOD("Good", 75), HIGH("High", 88), BEST("Best", 95);
        public final String label; public final int jpeg;
        Quality(String l, int j) { label = l; jpeg = j; }
        public Quality next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum Size {
        FULL("Full (sharpest)", 1.0f), LARGE("Large (recommended)", 0.75f), HALF("Half (smoothest)", 0.5f);
        public final String label; public final float scale;
        Size(String l, float s) { label = l; scale = s; }
        public Size next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public static final int[] FPS_CHOICES = {15, 24, 30, 45, 60};

    public Quality quality = Quality.GOOD;
    public Size size = Size.LARGE;
    public int fps = 24;
    public int outputFps = 60;             // video result fps (0 = same as recording); frames in between are blended
    public boolean showRecordingDot = true;
    public boolean stopWhenLeavingWorld = false;
    public boolean convertToMp4 = true; // only does something if ffmpeg is installed on the device
    public boolean showMessages = true;
    public boolean smoothGameplay = true;  // lower the recording rate automatically instead of lagging the game
    public boolean swapRedBlue = false;    // only for the case where red and blue look swapped
    public boolean recordSound = true;     // record the game's sound
    public boolean useMp4 = true;          // MP4 (hardware, works in social apps); off = AVI
    public boolean copyToMovies = true;    // Android: also copy finished MP4 to Movies/ChuklRecorder so gallery/social apps see it

    public static final int[] OUTPUT_CHOICES = {0, 60, 90, 120};

    public int nextOutputFps() {
        for (int i = 0; i < OUTPUT_CHOICES.length; i++) if (OUTPUT_CHOICES[i] == outputFps) return OUTPUT_CHOICES[(i + 1) % OUTPUT_CHOICES.length];
        return 60;
    }

    public int nextFps() {
        for (int i = 0; i < FPS_CHOICES.length; i++) if (FPS_CHOICES[i] == fps) return FPS_CHOICES[(i + 1) % FPS_CHOICES.length];
        return 24;
    }

    // ---- storage ----
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static RecorderConfig instance;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("chuklrecorder.json"); }

    public static RecorderConfig get() {
        if (instance == null) {
            try {
                Path p = path();
                if (Files.exists(p)) instance = GSON.fromJson(Files.readString(p), RecorderConfig.class);
            } catch (Exception ignored) { }
            if (instance == null) instance = new RecorderConfig();
            if (instance.quality == null) instance.quality = Quality.GOOD;
            if (instance.size == null) instance.size = Size.LARGE;
            if (instance.fps < 5 || instance.fps > 120) instance.fps = 24;
            if (instance.outputFps != 0 && (instance.outputFps < 30 || instance.outputFps > 240)) instance.outputFps = 60;
        }
        return instance;
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(this)); } catch (IOException ignored) { }
    }
}
