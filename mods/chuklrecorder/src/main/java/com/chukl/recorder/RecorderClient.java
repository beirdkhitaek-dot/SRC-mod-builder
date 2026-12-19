package com.chukl.recorder;

import com.chukl.recorder.config.RecorderConfig;
import com.chukl.recorder.ui.RecorderScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class RecorderClient implements ClientModInitializer {
    public static KeyMapping toggleKey, menuKey;
    /** 1.21.11 replaced the raw string category with a registered Category object. */
    private static final KeyMapping.Category CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath("chuklrecorder", "general"));

    @Override
    public void onInitializeClient() {
        RecorderConfig.get();

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.chuklrecorder.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, CATEGORY));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.chuklrecorder.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F10, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.consumeClick()) Recorder.toggle();
            while (menuKey.consumeClick()) mc.setScreen(new RecorderScreen(mc.screen));
        });

        // Touch-friendly: button in the pause menu (no keyboard needed on Android)
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof PauseScreen) {
                Button b = Button.builder(Component.literal(Recorder.isRecording() ? "Stop recording" : "Record"), btn -> {
                    Recorder.toggle();
                    mc.setScreen(null);
                }).bounds(6, 6, 90, 20).build();
                Screens.getButtons(screen).add(b);
                Button s = Button.builder(Component.literal("Recorder settings"), btn -> mc.setScreen(new RecorderScreen(screen)))
                    .bounds(6, 30, 90, 20).build();
                Screens.getButtons(screen).add(s);
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
            dispatcher.register(ClientCommandManager.literal("rec")
                .executes(c -> { Recorder.toggle(); return 1; })
                .then(ClientCommandManager.literal("start").executes(c -> { Recorder.start(); return 1; }))
                .then(ClientCommandManager.literal("stop").executes(c -> { Recorder.stop(); return 1; }))
                .then(ClientCommandManager.literal("settings").executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> mc.setScreen(new RecorderScreen(null)));
                    return 1;
                })));
        });

        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!Recorder.isRecording() || !RecorderConfig.get().showRecordingDot) return;
            Minecraft mc = Minecraft.getInstance();
            long s = Recorder.elapsedSeconds();
            String t = String.format("REC %02d:%02d", s / 60, s % 60);
            g.fill(4, 4, 12, 12, 0xFFE02020);
            g.drawString(mc.font, t, 16, 4, 0xFFFFFFFF, true);
        });

        // finish the file properly when the game closes or the player leaves the world (if enabled)
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Recorder.stop());
        Runtime.getRuntime().addShutdownHook(new Thread(Recorder::stop));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            if (RecorderConfig.get().stopWhenLeavingWorld) Recorder.stop();
        });
    }
}
