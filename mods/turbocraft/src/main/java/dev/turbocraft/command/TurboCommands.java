package dev.turbocraft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.EntityCuller;
import dev.turbocraft.core.ParticleBudget;
import dev.turbocraft.core.Preset;
import dev.turbocraft.core.VideoTuner;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * Client-side commands:
 * /turbocraft                 open the config screen
 * /turbocraft preset <name>   potato | balanced | quality
 * /turbocraft toggle          master on/off
 * /turbocraft status          counters
 * /turbocraft reload          re-read turbocraft.json
 */
public final class TurboCommands {
	private TurboCommands() {
	}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal("turbocraft")
			.executes(ctx -> {
				TurboCraft.openConfigRequested = true;
				return 1;
			});

		LiteralArgumentBuilder<FabricClientCommandSource> preset = ClientCommandManager.literal("preset");
		for (Preset p : Preset.values()) {
			preset.then(ClientCommandManager.literal(p.name().toLowerCase(Locale.ROOT)).executes(ctx -> {
				VideoTuner.apply(p);
				ctx.getSource().sendFeedback(Component.literal("[TurboCraft] Applied preset: " + p.label));
				return 1;
			}));
		}
		root.then(preset);

		root.then(ClientCommandManager.literal("toggle").executes(ctx -> {
			TurboConfig cfg = TurboConfig.get();
			cfg.enabled = !cfg.enabled;
			TurboConfig.save();
			ctx.getSource().sendFeedback(Component.literal("[TurboCraft] " + (cfg.enabled ? "enabled" : "disabled")));
			return 1;
		}));

		root.then(ClientCommandManager.literal("status").executes(ctx -> {
			TurboConfig cfg = TurboConfig.get();
			ctx.getSource().sendFeedback(Component.literal(
				"[TurboCraft] " + (cfg.enabled ? "ON" : "OFF")
					+ " | entities culled: " + EntityCuller.culledTotal
					+ " | particles blocked: " + ParticleBudget.blockedTotal
					+ " | adaptive RD: " + (cfg.adaptiveRenderDistance ? "on" : "off")));
			return 1;
		}));

		root.then(ClientCommandManager.literal("reload").executes(ctx -> {
			TurboConfig.load();
			EntityCuller.refresh();
			ctx.getSource().sendFeedback(Component.literal("[TurboCraft] Config reloaded"));
			return 1;
		}));

		dispatcher.register(root);
	}
}
