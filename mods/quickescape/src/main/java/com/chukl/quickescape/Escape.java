package com.chukl.quickescape;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** The escape run: send the command, retry until you have moved away, then put the view distance back. */
public final class Escape {
    private static boolean running;
    private static int ticks, tries, loweredFrom;
    private static boolean haveStart;
    private static double sx, sz;

    public static boolean isRunning() { return running; }

    /** Called when you join a server (or press the key). */
    public static void begin(Minecraft mc, boolean manual) {
        EscapeConfig c = EscapeConfig.get();
        if (!c.enabled && !manual) return;
        if (!manual && !c.serverContains.isBlank()) {
            ServerData sd = mc.getCurrentServer();
            String ip = sd == null || sd.ip == null ? "" : sd.ip.toLowerCase();
            if (!ip.contains(c.serverContains.toLowerCase().trim())) return;
        }
        running = true; ticks = 0; tries = 0; haveStart = false;
        if (c.lowerViewDistance && mc.options != null && loweredFrom == 0) {
            int cur = mc.options.renderDistance().get();
            if (cur > c.escapeViewDistance) {
                loweredFrom = cur; c.savedRenderDistance = cur; c.save();
                mc.options.renderDistance().set(c.escapeViewDistance);
            }
        }
    }

    public static void finish(Minecraft mc, String why) {
        if (running && why != null) say(mc, why);
        running = false;
        restoreView(mc);
    }

    private static void restoreView(Minecraft mc) {
        EscapeConfig c = EscapeConfig.get();
        int v = loweredFrom > 0 ? loweredFrom : c.savedRenderDistance;
        if (v > 0 && mc.options != null) mc.options.renderDistance().set(v);
        loweredFrom = 0;
        if (c.savedRenderDistance != 0) { c.savedRenderDistance = 0; c.save(); }
    }

    private static void say(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Quick Escape] " + text), false);
    }

    /** Every client tick. */
    public static void tick(Minecraft mc) {
        EscapeConfig c = EscapeConfig.get();
        if (!running) {
            // game was closed while the view distance was lowered: put it back
            if (c.savedRenderDistance > 0 && loweredFrom == 0 && mc.level == null) restoreView(mc);
            return;
        }
        if (mc.getConnection() == null) { finish(mc, null); return; }
        ticks++;
        Player p = mc.player;
        if (p != null && !haveStart && (p.getX() != 0 || p.getZ() != 0)) { haveStart = true; sx = p.getX(); sz = p.getZ(); }
        if (haveStart && p != null) {
            double dx = p.getX() - sx, dz = p.getZ() - sz;
            if (dx * dx + dz * dz > (double) c.movedBlocks * c.movedBlocks) { finish(mc, "You are away now. Done."); return; }
        }
        int first = c.firstDelaySeconds * 20, every = c.retrySeconds * 20;
        if (ticks >= first && (ticks - first) % every == 0) {
            if (tries >= c.maxTries) { finish(mc, "Stopped after " + tries + " tries."); return; }
            tries++;
            mc.getConnection().sendCommand(c.command.startsWith("/") ? c.command.substring(1) : c.command);
            say(mc, "Sent /" + c.command + " (try " + tries + ")");
        }
        if (ticks > 20 * 120) finish(mc, "Timed out.");
    }

    private Escape() { }
}
