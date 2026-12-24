package com.petey.paid.mobile;

import com.petey.core.input.Keybinds;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Wires the touch menu and the /petey command in. Never throws, so a failure here cannot stop the game. */
public final class MobileSupport {
    private static final Logger LOGGER = LoggerFactory.getLogger("Petey+");

    private MobileSupport() {}

    public static void init() {
        try {
            if (MobileDetect.isMobile()) {
                LOGGER.info("Mobile launcher detected ({}). Using the touch menu instead of ImGui.", MobileDetect.reason());
                useTouchMenu();
                // the client sets its own fallback while it starts; set ours again once every mod is loaded
                ClientLifecycleEvents.CLIENT_STARTED.register(client -> useTouchMenu());
            }
        } catch (Throwable t) {
            LOGGER.warn("Could not set up the touch menu", t);
        }

        try {
            ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                    dispatcher.register(ClientCommandManager.literal("petey").executes(context -> {
                        MinecraftClient mc = MinecraftClient.getInstance();
                        // open on the next tick, after the chat screen has closed itself
                        mc.send(() -> mc.setScreen(Keybinds.menuScreen(null)));
                        return 1;
                    })));
        } catch (Throwable t) {
            LOGGER.warn("Could not register the /petey command", t);
        }
    }

    private static void useTouchMenu() {
        Keybinds.fallbackMenu = MobileMenuScreen::new;
    }
}
