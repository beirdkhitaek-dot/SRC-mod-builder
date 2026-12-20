package com.chukl.farmfix;

import com.chukl.farmfix.config.FarmConfig;
import com.chukl.farmfix.ui.FarmScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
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

public class FarmFixClient implements ClientModInitializer {
    public static KeyMapping toggleKey, menuKey;
    private static final KeyMapping.Category CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath("farmfix", "general"));

    @Override
    public void onInitializeClient() {
        FarmConfig cfg = FarmConfig.get();

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.farmfix.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, CATEGORY));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.farmfix.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.consumeClick()) { cfg.manualOn = !cfg.manualOn; cfg.save(); FarmFix.clientTick(mc); }
            while (menuKey.consumeClick()) mc.setScreen(new FarmScreen(mc.screen));
            FarmFix.clientTick(mc);
        });

        // Touch-friendly: buttons in the pause menu (no keyboard needed on Android)
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof PauseScreen) {
                Button b = Button.builder(Component.literal("Farm mode: " + (cfg.manualOn ? "ON" : "auto")), btn -> {
                    cfg.manualOn = !cfg.manualOn; cfg.save();
                    btn.setMessage(Component.literal("Farm mode: " + (cfg.manualOn ? "ON" : "auto")));
                }).bounds(6, 54, 110, 20).build();
                Screens.getButtons(screen).add(b);
                Button s = Button.builder(Component.literal("Farm Fix settings"), btn -> mc.setScreen(new FarmScreen(screen)))
                    .bounds(6, 78, 110, 20).build();
                Screens.getButtons(screen).add(s);
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
            dispatcher.register(ClientCommandManager.literal("farmfix")
                .executes(c -> { cfg.manualOn = !cfg.manualOn; cfg.save(); return 1; })
                .then(ClientCommandManager.literal("settings").executes(c -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> mc.setScreen(new FarmScreen(null)));
                    return 1;
                })));
        });

        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!FarmFix.active || !cfg.showStatus) return;
            Minecraft mc = Minecraft.getInstance();
            String t = "Farm Fix ON  (" + FarmFix.entityCount + " entities, " + FarmFix.hiddenLastFrame + " hidden, FPS " + FarmFix.fpsNow + (FarmFix.loweredFrom > 0 ? ", view distance lowered" : "") + ")";
            g.fill(4, 16, 12, 24, 0xFF30C060);
            g.drawString(mc.font, t, 16, 16, 0xFFFFFFFF, true);
        });
    }
}
