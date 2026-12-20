package com.chukl.quickescape;

import com.chukl.quickescape.ui.EscapeScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class EscapeClient implements ClientModInitializer {
    public static KeyMapping nowKey, menuKey;
    private static final KeyMapping.Category CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath("quickescape", "general"));

    @Override
    public void onInitializeClient() {
        EscapeConfig.get();
        nowKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.quickescape.now", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, CATEGORY));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.quickescape.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F5, CATEGORY));

        // as early as possible: the moment the server lets us in
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> Escape.begin(mc, false));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> Escape.finish(mc, null));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (nowKey.consumeClick()) Escape.begin(mc, true);
            while (menuKey.consumeClick()) mc.setScreen(new EscapeScreen(mc.screen));
            Escape.tick(mc);
        });

        // touch-friendly buttons in the pause menu
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof PauseScreen) {
                Screens.getButtons(screen).add(Button.builder(Component.literal("Escape (/" + EscapeConfig.get().command + ")"), btn -> {
                    Escape.begin(mc, true);
                    mc.setScreen(null);
                }).bounds(6, 102, 110, 20).build());
                Screens.getButtons(screen).add(Button.builder(Component.literal("Escape settings"), btn -> mc.setScreen(new EscapeScreen(screen)))
                    .bounds(6, 126, 110, 20).build());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
            dispatcher.register(ClientCommandManager.literal("escape")
                .executes(c -> { Minecraft mc = Minecraft.getInstance(); mc.execute(() -> Escape.begin(mc, true)); return 1; })));
    }
}
