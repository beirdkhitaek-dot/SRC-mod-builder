package com.chukl.farmfix.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saved to config/farmfix.json. Few options, plain names, safe defaults. */
public final class FarmConfig {
    public enum Strength {
        LIGHT("Light", 64, 40, 150, 100, 200, 16, 96, 10),
        NORMAL("Normal (recommended)", 40, 24, 80, 50, 100, 8, 64, 20),
        STRONG("Strong", 28, 16, 40, 25, 50, 4, 48, 40),
        EXTREME("Extreme (max FPS)", 16, 10, 20, 12, 25, 2, 32, 80);
        public final String label;
        public final int entityRange, blockEntityRange, entityBudget, particleKeepPercent, blockEntityBudget, soundsPerTick, chunkNear, rebuildTicks;
        Strength(String l, int er, int ber, int budget, int keep, int beBudget, int sounds, int cn, int rt) {
            label = l; entityRange = er; blockEntityRange = ber; entityBudget = budget; particleKeepPercent = keep;
            blockEntityBudget = beBudget; soundsPerTick = sounds; chunkNear = cn; rebuildTicks = rt;
        }
        public Strength next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public boolean enabled = true;          // master switch
    public boolean autoMode = true;         // turn farm mode on by itself when there are many entities
    public int autoThreshold = 120;         // how many entities in the world before farm mode starts
    public boolean manualOn = false;        // forced on with the key / button
    public Strength strength = Strength.NORMAL;
    public boolean skipFarTicks = true;     // do not run client physics for hidden items / TNT / orbs
    public boolean thinParticles = true;
    public boolean slowFarChunks = true;    // far chunk meshes rebuild at most every second or so (pistons/observers change blocks every tick)
    public boolean autoRenderDistance = true; // lower render distance by itself when FPS is very low near a farm, put it back afterwards
    public int targetFps = 20;
    public int savedRenderDistance = 0;     // remembered so it can be restored even after a crash
    public boolean limitSounds = true;      // redstone farms play thousands of piston/hopper/dropper sounds
    public boolean hideFarBlockEntities = true;
    public boolean hideFarMobs = false;     // also hide far mobs (mob farms)
    public boolean showStatus = true;       // small text on screen while farm mode is on

    public static final int[] THRESHOLDS = {50, 80, 120, 200, 400};

    public int nextThreshold() {
        for (int i = 0; i < THRESHOLDS.length; i++) if (THRESHOLDS[i] == autoThreshold) return THRESHOLDS[(i + 1) % THRESHOLDS.length];
        return 120;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static FarmConfig instance;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("farmfix.json"); }

    public static FarmConfig get() {
        if (instance == null) {
            try {
                Path p = path();
                if (Files.exists(p)) instance = GSON.fromJson(Files.readString(p), FarmConfig.class);
            } catch (Exception ignored) { }
            if (instance == null) instance = new FarmConfig();
            if (instance.strength == null) instance.strength = Strength.NORMAL;
            if (instance.autoThreshold < 10) instance.autoThreshold = 120;
        }
        return instance;
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(this)); } catch (IOException ignored) { }
    }
}
