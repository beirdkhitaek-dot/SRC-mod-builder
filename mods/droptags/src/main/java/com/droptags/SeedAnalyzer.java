package com.droptags;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Seed Analyzer (singleplayer only).
 *
 * Prints the world seed of YOUR OWN singleplayer world (decimal and hex) and copies it to the
 * clipboard, so it can be pasted into a seed map. It reads the seed from the integrated server,
 * which you own. On multiplayer servers it does nothing: the client never receives the real
 * seed there, and this mod does not try to recover it.
 */
public final class SeedAnalyzer {

    public static boolean isAvailable() {
        return Minecraft.getInstance().getSingleplayerServer() != null;
    }

    public static void run() {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            say(mc, Component.literal("[SeedAnalyzer] Only available in a singleplayer world.").withStyle(ChatFormatting.RED));
            return;
        }

        long seed = server.overworld().getSeed();
        say(mc, Component.literal("[SeedAnalyzer] World seed").withStyle(ChatFormatting.AQUA));
        say(mc, Component.literal("  decimal ").withStyle(ChatFormatting.GRAY).append(Component.literal(Long.toString(seed)).withStyle(ChatFormatting.WHITE)));
        say(mc, Component.literal("  hex ").withStyle(ChatFormatting.GRAY).append(Component.literal("0x" + Long.toHexString(seed)).withStyle(ChatFormatting.WHITE)));
        mc.keyboardHandler.setClipboard(Long.toString(seed));
        say(mc, Component.literal("  copied to clipboard").withStyle(ChatFormatting.GRAY));
    }

    private static void say(Minecraft mc, Component msg) {
        mc.gui.getChat().addMessage(msg);
    }

    private SeedAnalyzer() {}
}
