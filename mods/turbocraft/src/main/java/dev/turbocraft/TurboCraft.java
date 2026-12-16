package dev.turbocraft;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.api.TurboCraftPlugin;
import dev.turbocraft.command.TurboCommands;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.AdaptiveRenderDistance;
import dev.turbocraft.core.EntityCuller;
import dev.turbocraft.core.ModCompat;
import dev.turbocraft.gui.TurboConfigScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TurboCraft implements ClientModInitializer {
	public static final String MOD_ID = "turbocraft";
	public static final Logger LOGGER = LoggerFactory.getLogger("TurboCraft");

	/** Set by the /turbocraft command; the screen opens on the next tick (after the chat screen closes). */
	public static volatile boolean openConfigRequested = false;

	@Override
	public void onInitializeClient() {
		TurboConfig.load();
		EntityCuller.refresh();
		loadPlugins();
		ModCompat.logSummary();

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (openConfigRequested) {
				openConfigRequested = false;
				client.setScreen(new TurboConfigScreen(client.screen));
			}
			AdaptiveRenderDistance.tick(client);
		});

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> AdaptiveRenderDistance.onJoin(client));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			AdaptiveRenderDistance.onLeave(client);
			if (TurboConfig.get().enabled && TurboConfig.get().gcOnDisconnect) {
				Thread gc = new Thread(System::gc, "TurboCraft-GC");
				gc.setDaemon(true);
				gc.start();
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(AdaptiveRenderDistance::restore);

		ClientCommandRegistrationCallback.EVENT.register(
			(dispatcher, registryAccess) -> TurboCommands.register(dispatcher));

		LOGGER.info("TurboCraft loaded.");
	}

	private static void loadPlugins() {
		for (EntrypointContainer<TurboCraftPlugin> container
			: FabricLoader.getInstance().getEntrypointContainers(MOD_ID, TurboCraftPlugin.class)) {
			try {
				container.getEntrypoint().register(TurboCraftApi.INSTANCE);
				LOGGER.info("Loaded TurboCraft plugin from {}", container.getProvider().getMetadata().getId());
			} catch (Throwable t) {
				LOGGER.error("TurboCraft plugin from {} failed", container.getProvider().getMetadata().getId(), t);
			}
		}
	}
}
