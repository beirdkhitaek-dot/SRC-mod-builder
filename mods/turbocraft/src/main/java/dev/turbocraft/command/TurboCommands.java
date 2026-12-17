package dev.turbocraft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.turbocraft.TurboCraft;
import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.BlockEntityCuller;
import dev.turbocraft.core.ChunkThrottle;
import dev.turbocraft.core.EntityCuller;
import dev.turbocraft.core.EntityLod;
import dev.turbocraft.core.FrameTimeTuner;
import dev.turbocraft.core.FrameTimer;
import dev.turbocraft.core.HeapMonitor;
import dev.turbocraft.core.ModCompat;
import dev.turbocraft.core.ParticleBudget;
import dev.turbocraft.core.Preset;
import dev.turbocraft.core.ProfileManager;
import dev.turbocraft.core.TurboRuntime;
import dev.turbocraft.core.VideoTuner;
import dev.turbocraft.vanilla.WorldAccess;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * Client-side commands (all under /turbocraft):
 * <pre>
 * (none)                       open the config screen
 * preset potato|balanced|quality
 * toggle                       master on/off
 * status                       counters and current tuner state
 * reload                       re-read turbocraft.json
 * profiler [on|off]            profiler overlay
 * profile [overworld|nether|end|combat|auto]   force a profile
 * heap [free]                  memory status / free memory now
 * compat                       detected mods and what was switched off
 * export [file]                copy the config to the clipboard (or write config/turbocraft-export.json)
 * import [file]                load from the clipboard (or config/turbocraft-import.json)
 * apply &lt;pluginPreset&gt;         preset registered by another mod
 * tuner reset                  reset the tuner level
 * </pre>
 */
public final class TurboCommands {
	private TurboCommands() {
	}

	private static void say(com.mojang.brigadier.context.CommandContext<FabricClientCommandSource> ctx, String text) {
		ctx.getSource().sendFeedback(Component.literal("[TurboCraft] " + text));
	}

	/** Re-applies everything derived from the config after it was changed by a command. */
	public static void changed() {
		TurboConfig.save();
		EntityCuller.refresh();
		TurboRuntime.recompute();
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
				say(ctx, "Applied preset: " + p.label);
				return 1;
			}));
		}
		root.then(preset);

		root.then(ClientCommandManager.literal("toggle").executes(ctx -> {
			TurboConfig cfg = TurboConfig.get();
			cfg.enabled = !cfg.enabled;
			changed();
			say(ctx, cfg.enabled ? "enabled" : "disabled");
			return 1;
		}));

		root.then(ClientCommandManager.literal("status").executes(ctx -> {
			TurboConfig cfg = TurboConfig.get();
			say(ctx, (cfg.enabled ? "ON" : "OFF") + " | " + String.format(Locale.ROOT, "%.0f FPS (%.1f ms, target %.1f ms)",
				FrameTimer.fps(), FrameTimer.emaMs(), FrameTimeTuner.targetMs()));
			say(ctx, "Tuner level " + FrameTimeTuner.level() + "/" + FrameTimeTuner.MAX_LEVEL
				+ " | profile " + ProfileManager.activeId()
				+ " | cull " + TurboRuntime.entityCullBlocks + " blocks | particles " + TurboRuntime.particleCap + "/tick");
			say(ctx, "Culled (last frame): entities " + EntityCuller.culledLastFrame + ", block entities "
				+ BlockEntityCuller.culledLastFrame + ", LOD " + EntityLod.lodLastFrame
				+ " | chunk rebuilds postponed " + ChunkThrottle.deferredTotal
				+ " | particles blocked " + ParticleBudget.blockedTotal);
			return 1;
		}));

		root.then(ClientCommandManager.literal("reload").executes(ctx -> {
			TurboConfig.load();
			EntityCuller.refresh();
			TurboRuntime.recompute();
			say(ctx, "Config reloaded");
			return 1;
		}));

		root.then(ClientCommandManager.literal("profiler")
			.executes(ctx -> {
				TurboConfig cfg = TurboConfig.get();
				cfg.profilerOverlay = !cfg.profilerOverlay;
				changed();
				say(ctx, "Profiler overlay " + (cfg.profilerOverlay ? "on" : "off"));
				return 1;
			})
			.then(ClientCommandManager.literal("on").executes(ctx -> {
				TurboConfig.get().profilerOverlay = true;
				changed();
				say(ctx, "Profiler overlay on");
				return 1;
			}))
			.then(ClientCommandManager.literal("off").executes(ctx -> {
				TurboConfig.get().profilerOverlay = false;
				changed();
				say(ctx, "Profiler overlay off");
				return 1;
			})));

		SuggestionProvider<FabricClientCommandSource> profileNames = (ctx, builder) ->
			SharedSuggestionProvider.suggest(List.of("auto", "overworld", "nether", "end", "combat"), builder);
		root.then(ClientCommandManager.literal("profile")
			.executes(ctx -> {
				say(ctx, "Active profile: " + ProfileManager.activeId()
					+ (ProfileManager.forced() != null ? " (forced)" : " (automatic)"));
				return 1;
			})
			.then(ClientCommandManager.argument("name", StringArgumentType.word()).suggests(profileNames)
				.executes(ctx -> {
					String name = StringArgumentType.getString(ctx, "name").toLowerCase(Locale.ROOT);
					if (name.equals("auto")) {
						ProfileManager.setForced(null);
						TurboRuntime.recompute();
						say(ctx, "Profile selection is automatic again");
						return 1;
					}
					if (!List.of(TurboConfig.PROFILE_IDS).contains(name)) {
						say(ctx, "Unknown profile. Use overworld, nether, end, combat or auto.");
						return 0;
					}
					ProfileManager.setForced(name);
					TurboRuntime.recompute();
					say(ctx, "Profile forced to " + name);
					return 1;
				})));

		root.then(ClientCommandManager.literal("heap")
			.executes(ctx -> {
				say(ctx, HeapMonitor.usedMb + " / " + HeapMonitor.maxMb + " MB used ("
					+ Math.round(HeapMonitor.usedPercent) + "%, live "
					+ Math.round(HeapMonitor.livePercent) + "%)"
					+ (HeapMonitor.pressure() ? " - LOW MEMORY" : ""));
				return 1;
			})
			.then(ClientCommandManager.literal("free").executes(ctx -> {
				HeapMonitor.freeNow();
				say(ctx, "Garbage collection requested");
				return 1;
			})));

		root.then(ClientCommandManager.literal("compat").executes(ctx -> {
			List<String> lines = ModCompat.summaryLines();
			if (lines.isEmpty()) {
				say(ctx, "No overlapping performance mods detected.");
			}
			for (String line : lines) {
				say(ctx, line);
			}
			say(ctx, "Auto-compat is " + (TurboConfig.get().autoCompat ? "on" : "off"));
			return 1;
		}));

		root.then(ClientCommandManager.literal("export")
			.executes(ctx -> {
				boolean ok = WorldAccess.setClipboard(TurboConfig.toExportString());
				say(ctx, ok ? "Config copied to the clipboard" : "Could not access the clipboard, use: /turbocraft export file");
				return ok ? 1 : 0;
			})
			.then(ClientCommandManager.literal("file").executes(ctx -> {
				String err = TurboConfig.exportToFile();
				say(ctx, err == null ? "Written to config/turbocraft-export.json" : "Export failed: " + err);
				return err == null ? 1 : 0;
			})));

		root.then(ClientCommandManager.literal("import")
			.executes(ctx -> {
				String err = TurboConfig.importFromString(WorldAccess.clipboard());
				if (err == null) {
					EntityCuller.refresh();
					TurboRuntime.recompute();
				}
				say(ctx, err == null ? "Config imported from the clipboard (old one saved as turbocraft.json.bak)"
					: "Import failed: " + err);
				return err == null ? 1 : 0;
			})
			.then(ClientCommandManager.literal("file").executes(ctx -> {
				String err = TurboConfig.importFromFile();
				if (err == null) {
					EntityCuller.refresh();
					TurboRuntime.recompute();
				}
				say(ctx, err == null ? "Config imported from config/turbocraft-import.json"
					: "Import failed: " + err);
				return err == null ? 1 : 0;
			})));

		SuggestionProvider<FabricClientCommandSource> pluginPresets = (ctx, builder) ->
			SharedSuggestionProvider.suggest(TurboCraftApi.INSTANCE.presetIds(), builder);
		root.then(ClientCommandManager.literal("apply")
			.then(ClientCommandManager.argument("preset", StringArgumentType.word()).suggests(pluginPresets)
				.executes(ctx -> {
					String id = StringArgumentType.getString(ctx, "preset");
					boolean ok = TurboCraftApi.INSTANCE.applyPreset(id);
					if (ok) {
						changed();
					}
					say(ctx, ok ? "Applied preset " + id : "No such plugin preset: " + id);
					return ok ? 1 : 0;
				})));

		root.then(ClientCommandManager.literal("tuner")
			.then(ClientCommandManager.literal("reset").executes(ctx -> {
				FrameTimeTuner.resetLevel();
				TurboRuntime.recompute();
				say(ctx, "Tuner reset to level 0");
				return 1;
			})));

		dispatcher.register(root);
	}
}
