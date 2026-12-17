package dev.turbocraft;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.api.TurboCraftPlugin;
import dev.turbocraft.command.TurboCommands;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.EntityCuller;
import dev.turbocraft.core.FrameTimeTuner;
import dev.turbocraft.core.ModCompat;
import dev.turbocraft.core.TurboRuntime;
import dev.turbocraft.gui.ProfilerOverlay;
import dev.turbocraft.gui.TurboConfigScreen;
import dev.turbocraft.vanilla.CombatHooks;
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
		ModCompat.init();
		EntityCuller.refresh();
		loadPlugins();
		ModCompat.logSummary();
		CombatHooks.register();
		ProfilerOverlay.register();

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (openConfigRequested) {
				openConfigRequested = false;
				client.setScreen(new TurboConfigScreen(client.screen));
			}
			try {
				TurboRuntime.tick();
			} catch (Throwable t) {
				LOGGER.error("TurboCraft tick failed", t);
			}
		});

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> TurboRuntime.onJoin());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			TurboRuntime.onLeave();
			if (TurboConfig.get().enabled && TurboConfig.get().gcOnDisconnect) {
				Thread gc = new Thread(System::gc, "TurboCraft-GC");
				gc.setDaemon(true);
				gc.start();
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> FrameTimeTuner.restore());

		ClientCommandRegistrationCallback.EVENT.register(
			(dispatcher, registryAccess) -> TurboCommands.register(dispatcher));

		LOGGER.info("TurboCraft {} loaded.", FabricLoader.getInstance().getModContainer(MOD_ID)
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?"));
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
