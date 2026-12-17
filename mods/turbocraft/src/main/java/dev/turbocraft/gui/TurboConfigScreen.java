package dev.turbocraft.gui;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.command.TurboCommands;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.FrameTimeTuner;
import dev.turbocraft.core.ModCompat;
import dev.turbocraft.core.Preset;
import dev.turbocraft.core.VideoTuner;
import dev.turbocraft.vanilla.WorldAccess;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Touch-friendly config: one scrollable list with tall rows. Drag anywhere to scroll, tap a row to use it.
 * Rows are drawn and hit-tested by hand (not vanilla widgets) so a finger drag never triggers a button.
 */
public class TurboConfigScreen extends Screen {
	private static final int ROW_H = 30;
	private static final int GAP = 4;
	private static final int FOOTER_H = 36;
	private static final int HEADER_H = 26;

	private final Screen parent;
	private final List<Row> rows = new ArrayList<>();
	private double scroll = 0;
	private int contentH = 0;
	private int listX, listW;

	// pointer tracking
	private boolean pressing = false;
	private boolean dragged = false;
	private double pressX, pressY;
	private String status = "";

	public TurboConfigScreen(Screen parent) {
		super(Component.literal("TurboCraft"));
		this.parent = parent;
	}

	// ------------------------------------------------------------ rows

	private abstract static class Row {
		int h = ROW_H;
		abstract void layout(net.minecraft.client.gui.Font font, int w);
		abstract void draw(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int y, int w, boolean hover);
		void tap(int relX, int w) {
		}
	}

	private static final int COL_BG = 0xCC202020;
	private static final int COL_BG_HOVER = 0xCC303030;
	private static final int COL_ON = 0xFF2E9E4F;
	private static final int COL_OFF = 0xFF8A3030;
	private static final int COL_LOCK = 0xFF555555;

	private Row header(String text) {
		return new Row() {
			void layout(net.minecraft.client.gui.Font f, int w) {
				h = 24;
			}

			void draw(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, boolean hv) {
				g.fill(x, y + 20, x + w, y + 21, 0xFF666666);
				g.drawString(f, text, x + 2, y + 8, 0xFFFFD27F);
			}
		};
	}

	private Row note(String text) {
		List<String> lines = new ArrayList<>();
		return new Row() {
			void layout(net.minecraft.client.gui.Font f, int w) {
				lines.clear();
				StringBuilder cur = new StringBuilder();
				for (String word : text.split(" ")) {
					String t = cur.length() == 0 ? word : cur + " " + word;
					if (f.width(t) > w - 8 && cur.length() > 0) {
						lines.add(cur.toString());
						cur = new StringBuilder(word);
					} else {
						cur = new StringBuilder(t);
					}
				}
				if (cur.length() > 0) {
					lines.add(cur.toString());
				}
				h = lines.size() * 10 + 4;
			}

			void draw(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, boolean hv) {
				for (int i = 0; i < lines.size(); i++) {
					g.drawString(f, lines.get(i), x + 4, y + 2 + i * 10, 0xFFAAAAAA);
				}
			}
		};
	}

	private Row toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
		return toggle(label, get, set, () -> null);
	}

	private Row toggle(String label, BooleanSupplier get, Consumer<Boolean> set, Supplier<String> lockedBy) {
		return new Row() {
			void layout(net.minecraft.client.gui.Font f, int w) {
			}

			void draw(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, boolean hv) {
				String lock = lockedBy.get();
				g.fill(x, y, x + w, y + h, hv && lock == null ? COL_BG_HOVER : COL_BG);
				g.drawString(f, label, x + 8, y + 6, lock == null ? 0xFFFFFFFF : 0xFF888888);
				if (lock != null) {
					g.drawString(f, "off: handled by " + lock, x + 8, y + 17, 0xFFAA8855);
				}
				boolean on = lock == null && get.getAsBoolean();
				int bw = 52;
				g.fill(x + w - bw - 6, y + 4, x + w - 6, y + h - 4, lock != null ? COL_LOCK : on ? COL_ON : COL_OFF);
				String s = lock != null ? "OFF" : on ? "ON" : "OFF";
				g.drawString(f, s, x + w - 6 - bw / 2 - f.width(s) / 2, y + 11, 0xFFFFFFFF);
			}

			void tap(int rx, int w) {
				if (lockedBy.get() == null) {
					set.accept(!get.getAsBoolean());
					changed();
				}
			}
		};
	}

	private Row stepper(String label, IntSupplier get, IntConsumer set, int min, int max, int step, String unit) {
		return new Row() {
			void layout(net.minecraft.client.gui.Font f, int w) {
			}

			void draw(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, boolean hv) {
				g.fill(x, y, x + w, y + h, COL_BG);
				g.drawString(f, label, x + 8, y + 11, 0xFFFFFFFF);
				int bw = 34;
				int right = x + w - 6;
				g.fill(right - bw, y + 3, right, y + h - 3, 0xFF3A5F8F);
				g.drawString(f, "+", right - bw / 2 - 2, y + 11, 0xFFFFFFFF);
				String v = get.getAsInt() + unit;
				int vw = 64;
				g.drawString(f, v, right - bw - 4 - vw / 2 - f.width(v) / 2, y + 11, 0xFFFFFF55);
				int left = right - bw - vw - 8;
				g.fill(left - bw, y + 3, left, y + h - 3, 0xFF3A5F8F);
				g.drawString(f, "-", left - bw / 2 - 2, y + 11, 0xFFFFFFFF);
			}

			void tap(int rx, int w) {
				int bw = 34;
				int right = w - 6;
				int left = right - bw - 64 - 8;
				int v = get.getAsInt();
				if (rx >= right - bw) {
					v = Math.min(max, v + step);
				} else if (rx >= left - bw && rx < left) {
					v = Math.max(min, v - step);
				} else {
					return;
				}
				set.accept(v);
				changed();
			}
		};
	}

	private Row action(String label, Runnable run) {
		return new Row() {
			void layout(net.minecraft.client.gui.Font f, int w) {
			}

			void draw(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, boolean hv) {
				g.fill(x, y, x + w, y + h, hv ? 0xFF4A6FA5 : 0xFF3A5F8F);
				g.drawString(f, label, x + w / 2 - f.width(label) / 2, y + 11, 0xFFFFFFFF);
			}

			void tap(int rx, int w) {
				run.run();
			}
		};
	}

	private Row info(Supplier<String> text) {
		return new Row() {
			void layout(net.minecraft.client.gui.Font f, int w) {
				h = 14;
			}

			void draw(GuiGraphics g, net.minecraft.client.gui.Font f, int x, int y, int w, boolean hv) {
				g.drawString(f, text.get(), x + 4, y + 3, 0xFF9FD3FF);
			}
		};
	}

	// ------------------------------------------------------------ content

	private static void changed() {
		TurboCommands.changed();
	}

	private void build() {
		rows.clear();
		TurboConfig c = TurboConfig.get();

		rows.add(header("General"));
		rows.add(toggle("TurboCraft enabled (master switch)", () -> c.enabled, v -> c.enabled = v));
		rows.add(toggle("Disable overlapping features when other mods are found", () -> c.autoCompat, v -> c.autoCompat = v));
		rows.add(toggle("Free memory when leaving a world", () -> c.gcOnDisconnect, v -> c.gcOnDisconnect = v));

		rows.add(header("Presets"));
		rows.add(note("Changes the vanilla video options in one tap."));
		for (Preset p : Preset.values()) {
			rows.add(action(p.label, () -> {
				VideoTuner.apply(p);
				status = "Applied preset " + p.label;
			}));
		}
		for (TurboCraftApi.PresetDef p : TurboCraftApi.INSTANCE.presets()) {
			rows.add(action(p.label() + " (plugin)", () -> {
				status = TurboCraftApi.INSTANCE.applyPreset(p.id()) ? "Applied " + p.label() : "Preset failed";
				changed();
				build();
			}));
		}

		rows.add(header("Frame-time tuner"));
		rows.add(note("Watches how long frames take and lowers render distance, particles and entity distance "
			+ "together when the game is too slow, then raises them back slowly."));
		rows.add(toggle("Tuner on", () -> c.adaptiveRenderDistance, v -> c.adaptiveRenderDistance = v));
		rows.add(stepper("Target FPS", () -> c.targetFps, v -> c.targetFps = v, 15, 120, 5, ""));
		rows.add(toggle("Adjust render distance", () -> c.tunerAdjustRenderDistance, v -> c.tunerAdjustRenderDistance = v));
		rows.add(toggle("Adjust particle limit", () -> c.tunerAdjustParticles, v -> c.tunerAdjustParticles = v));
		rows.add(toggle("Adjust entity distance", () -> c.tunerAdjustEntityCull, v -> c.tunerAdjustEntityCull = v));
		rows.add(stepper("Lowest render distance", () -> c.minRenderDistance, v -> c.minRenderDistance = v, 2, 32, 1, " ch"));
		rows.add(stepper("Highest render distance", () -> c.maxRenderDistance, v -> c.maxRenderDistance = v, 2, 32, 1, " ch"));
		rows.add(info(() -> "Now: level " + FrameTimeTuner.level() + "/" + FrameTimeTuner.MAX_LEVEL));
		rows.add(action("Reset tuner", () -> {
			FrameTimeTuner.resetLevel();
			changed();
			status = "Tuner reset";
		}));

		rows.add(header("Profiler overlay"));
		rows.add(toggle("Show profiler", () -> c.profilerOverlay, v -> c.profilerOverlay = v));
		rows.add(stepper("Rows in top lists", () -> c.profilerTopCount, v -> c.profilerTopCount = v, 1, 8, 1, ""));
		rows.add(toggle("Show on the right side", () -> c.profilerCorner == 1, v -> c.profilerCorner = v ? 1 : 0));

		rows.add(header("Entities"));
		rows.add(toggle("Entity culling", () -> c.entityCulling, v -> c.entityCulling = v,
			() -> ModCompat.offBecauseOf(ModCompat.Feature.ENTITY_CULL)));
		rows.add(stepper("Mob distance", () -> c.entityCullDistance, v -> c.entityCullDistance = v, 16, 256, 8, " b"));
		rows.add(stepper("Item distance", () -> c.itemCullDistance, v -> c.itemCullDistance = v, 8, 128, 8, " b"));
		rows.add(toggle("Never cull players", () -> c.neverCullPlayers, v -> c.neverCullPlayers = v));

		rows.add(header("Entity detail (LOD)"));
		rows.add(toggle("Simplify far entities", () -> c.entityLod, v -> c.entityLod = v));
		rows.add(stepper("LOD distance", () -> c.entityLodDistance, v -> c.entityLodDistance = v, 8, 128, 4, " b"));
		rows.add(toggle("Hide name tags", () -> c.lodSkipNameTags, v -> c.lodSkipNameTags = v));
		rows.add(toggle("Skip shadows", () -> c.lodSkipShadows, v -> c.lodSkipShadows = v));
		rows.add(toggle("Freeze walk animations", () -> c.lodSkipAnimations, v -> c.lodSkipAnimations = v));
		rows.add(toggle("Also affect other players", () -> c.lodAffectsPlayers, v -> c.lodAffectsPlayers = v));

		rows.add(header("Block entities"));
		rows.add(toggle("Block entity culling", () -> c.blockEntityCulling, v -> c.blockEntityCulling = v,
			() -> ModCompat.offBecauseOf(ModCompat.Feature.BLOCK_ENTITY_CULL)));
		rows.add(stepper("Never drawn beyond", () -> c.blockEntityDistance, v -> c.blockEntityDistance = v, 16, 128, 4, " b"));
		rows.add(stepper("Fully drawn within", () -> c.blockEntityNearDistance, v -> c.blockEntityNearDistance = v, 8, 96, 4, " b"));
		rows.add(stepper("Drawn per frame in between", () -> c.blockEntityFarBudget, v -> c.blockEntityFarBudget = v, 0, 200, 4, ""));
		rows.add(toggle("Chests", () -> c.cullChests, v -> c.cullChests = v));
		rows.add(toggle("Signs", () -> c.cullSigns, v -> c.cullSigns = v));
		rows.add(toggle("Banners", () -> c.cullBanners, v -> c.cullBanners = v));
		rows.add(toggle("Beds", () -> c.cullBeds, v -> c.cullBeds = v));

		rows.add(header("Particles"));
		rows.add(toggle("Limit particles", () -> c.particleLimiter, v -> c.particleLimiter = v));
		rows.add(stepper("Max new particles per tick", () -> c.maxParticlesPerTick, v -> c.maxParticlesPerTick = v, 20, 1000, 10, ""));

		rows.add(header("Chunk stutter"));
		rows.add(note("When frames are slow, spreads chunk rebuilds and uploads over several frames."));
		rows.add(toggle("Chunk rebuild throttling", () -> c.chunkThrottle, v -> c.chunkThrottle = v,
			() -> ModCompat.offBecauseOf(ModCompat.Feature.CHUNK_THROTTLE)));
		rows.add(stepper("Rebuilds per frame", () -> c.chunkRebuildsPerFrame, v -> c.chunkRebuildsPerFrame = v, 1, 16, 1, ""));
		rows.add(stepper("Uploads per frame", () -> c.chunkUploadsPerFrame, v -> c.chunkUploadsPerFrame = v, 1, 16, 1, ""));

		rows.add(header("Profiles"));
		rows.add(note("Different limits for Overworld, Nether, End and fights. Per-profile values are in turbocraft.json "
			+ "(profiles) and can be edited through export / import."));
		rows.add(toggle("Use profiles", () -> c.profilesEnabled, v -> c.profilesEnabled = v));
		rows.add(stepper("Combat lasts", () -> c.combatSeconds, v -> c.combatSeconds = v, 2, 30, 1, " s"));

		rows.add(header("Memory"));
		rows.add(toggle("Memory monitor (warn when low)", () -> c.heapMonitor, v -> c.heapMonitor = v));
		rows.add(stepper("Warn at", () -> c.heapWarnPercent, v -> c.heapWarnPercent = v, 50, 98, 1, "%"));
		rows.add(toggle("Free memory automatically", () -> c.heapAutoFree, v -> c.heapAutoFree = v,
			() -> ModCompat.offBecauseOf(ModCompat.Feature.HEAP_AUTOFREE)));
		rows.add(stepper("Free at", () -> c.heapFreePercent, v -> c.heapFreePercent = v, 60, 99, 1, "%"));
		rows.add(action("Free memory now", () -> {
			dev.turbocraft.core.HeapMonitor.freeNow();
			status = "Memory cleanup requested";
		}));

		List<String> detected = ModCompat.summaryLines();
		rows.add(header("Other mods"));
		if (detected.isEmpty()) {
			rows.add(note("No overlapping performance mods detected."));
		}
		for (String line : detected) {
			rows.add(note(line));
		}

		List<TurboCraftApi.SettingDef> ps = TurboCraftApi.INSTANCE.settings();
		if (!ps.isEmpty()) {
			rows.add(header("Added by other mods"));
			for (TurboCraftApi.SettingDef s : ps) {
				if (s.isToggle()) {
					rows.add(toggle(s.label(), () -> TurboCraftApi.INSTANCE.getBoolean(s.id()),
						v -> TurboCraftApi.INSTANCE.setValue(s.id(), String.valueOf(v))));
				} else {
					rows.add(stepper(s.label(), () -> TurboCraftApi.INSTANCE.getInt(s.id()),
						v -> TurboCraftApi.INSTANCE.setValue(s.id(), String.valueOf(v)), s.min(), s.max(), s.step(), ""));
				}
			}
		}

		rows.add(header("Backup"));
		rows.add(action("Copy settings to clipboard", () ->
			status = WorldAccess.setClipboard(TurboConfig.toExportString()) ? "Copied to clipboard" : "Clipboard not available"));
		rows.add(action("Paste settings from clipboard", () -> {
			String err = TurboConfig.importFromString(WorldAccess.clipboard());
			status = err == null ? "Imported (old settings saved as turbocraft.json.bak)" : "Import failed: " + err;
			if (err == null) {
				changed();
				build();
			}
		}));
		rows.add(action("Export to file (config/turbocraft-export.json)", () -> {
			String err = TurboConfig.exportToFile();
			status = err == null ? "Saved config/turbocraft-export.json" : "Export failed: " + err;
		}));
		rows.add(action("Import from file (config/turbocraft-import.json)", () -> {
			String err = TurboConfig.importFromFile();
			status = err == null ? "Imported from file" : "Import failed: " + err;
			if (err == null) {
				changed();
				build();
			}
		}));
		rows.add(action("Reset everything to defaults", () -> {
			TurboConfig.resetToDefaults();
			changed();
			status = "Reset to defaults";
			build();
		}));
		layoutRows();
	}

	private void layoutRows() {
		if (font == null) {
			return;
		}
		contentH = 0;
		for (Row r : rows) {
			r.layout(font, listW);
			contentH += r.h + GAP;
		}
	}

	// ------------------------------------------------------------ screen

	@Override
	protected void init() {
		listW = Math.min(this.width - 16, 420);
		listX = (this.width - listW) / 2;
		build();
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(this.width / 2 - 60, this.height - FOOTER_H + 6, 120, 24).build());
	}

	private int viewTop() {
		return HEADER_H;
	}

	private int viewBottom() {
		return this.height - FOOTER_H;
	}

	private double maxScroll() {
		return Math.max(0, contentH - (viewBottom() - viewTop()));
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float delta) {
		g.fill(0, 0, this.width, this.height, 0xE0101010);
		g.drawCenteredString(this.font, "TurboCraft 2.0", this.width / 2, 9, 0xFFFFFFFF);

		scroll = Math.max(0, Math.min(maxScroll(), scroll));
		g.enableScissor(0, viewTop(), this.width, viewBottom());
		int y = viewTop() - (int) scroll;
		for (Row r : rows) {
			if (y + r.h >= viewTop() && y <= viewBottom()) {
				boolean hover = mx >= listX && mx < listX + listW && my >= y && my < y + r.h && !pressing;
				r.draw(g, this.font, listX, y, listW, hover);
			}
			y += r.h + GAP;
		}
		g.disableScissor();

		if (maxScroll() > 0) { // scroll bar
			int trackH = viewBottom() - viewTop();
			int barH = Math.max(20, (int) (trackH * (trackH / (double) contentH)));
			int barY = viewTop() + (int) ((trackH - barH) * (scroll / maxScroll()));
			g.fill(this.width - 4, barY, this.width - 1, barY + barH, 0x99FFFFFF);
		}
		if (!status.isEmpty()) {
			g.drawCenteredString(this.font, status, this.width / 2, viewBottom() - 11, 0xFF55FF55);
		}
		super.render(g, mx, my, delta);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.y() >= viewTop() && event.y() < viewBottom()) {
			pressing = true;
			dragged = false;
			pressX = event.x();
			pressY = event.y();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (pressing) {
			if (dragged || Math.abs(event.y() - pressY) > 6 || Math.abs(event.x() - pressX) > 6) {
				dragged = true;
				scroll -= dy;
			}
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (pressing) {
			pressing = false;
			if (!dragged) {
				tapAt(pressX, pressY);
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	private void tapAt(double mx, double my) {
		if (mx < listX || mx >= listX + listW) {
			return;
		}
		int y = viewTop() - (int) scroll;
		for (Row r : rows) {
			if (my >= y && my < y + r.h) {
				status = "";
				r.tap((int) mx - listX, listW);
				return;
			}
			y += r.h + GAP;
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double hAmount, double vAmount) {
		scroll -= vAmount * 24;
		return true;
	}

	@Override
	public void onClose() {
		TurboConfig.save();
		this.minecraft.setScreen(parent);
	}
}
