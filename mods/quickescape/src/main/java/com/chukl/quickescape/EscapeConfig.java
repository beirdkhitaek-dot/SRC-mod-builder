package com.chukl.quickescape;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Saved to config/quickescape.json. */
public final class EscapeConfig {
    public boolean enabled = true;
    public String command = "rtp east";       // sent without the slash
    public String serverContains = "donut";   // only on servers whose address contains this (empty = every server)
    public int firstDelaySeconds = 2;         // wait this long after joining before the first try
    public int retrySeconds = 4;              // time between tries (very fast repeats can get you muted)
    public int maxTries = 12;
    public int movedBlocks = 100;             // counts as escaped when you are this far from where you joined
    public boolean lowerViewDistance = true;  // tiny view distance while escaping, put back afterwards
    public int escapeViewDistance = 2;
    public int savedRenderDistance = 0;       // remembered so it can be restored even after a crash

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EscapeConfig instance;

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("quickescape.json"); }

    public static EscapeConfig get() {
        if (instance == null) {
            try {
                Path p = path();
                if (Files.exists(p)) instance = GSON.fromJson(Files.readString(p), EscapeConfig.class);
            } catch (Exception ignored) { }
            if (instance == null) instance = new EscapeConfig();
            if (instance.command == null || instance.command.isBlank()) instance.command = "rtp east";
            if (instance.serverContains == null) instance.serverContains = "";
            if (instance.retrySeconds < 1) instance.retrySeconds = 1;
            if (instance.maxTries < 1) instance.maxTries = 12;
            if (instance.escapeViewDistance < 2) instance.escapeViewDistance = 2;
        }
        return instance;
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(this)); } catch (Exception ignored) { }
    }
}
