package dev.turbocraft.gui;

import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.BlockEntityCuller;
import dev.turbocraft.core.ChunkThrottle;
import dev.turbocraft.core.EntityCuller;
import dev.turbocraft.core.EntityLod;
import dev.turbocraft.core.FrameTimeTuner;
import dev.turbocraft.core.FrameTimer;
import dev.turbocraft.core.HeapMonitor;
import dev.turbocraft.core.ProfileManager;
import dev.turbocraft.core.TurboRuntime;
import dev.turbocraft.profiler.Profiler;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Locale;

/** The in-game profiler: FPS, frame-time graph, heap, tuner state and the most expensive entity / particle types. */
public final class ProfilerOverlay {
	private static final int GRAPH_W = 120;
	private static final int GRAPH_H = 36;
	private static final float[] buf = new float[GRAPH_W];

	private ProfilerOverlay() {
	}

	public static void register() {
		try {
			HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
				Identifier.fromNamespaceAndPath(TurboCraft.MOD_ID, "profiler"),
				(graphics, tickCounter) -> render(graphics));
		} catch (Throwable t) {
			TurboCraft.LOGGER.warn("HudElementRegistry unavailable, falling back to HudRenderCallback", t);
			HudRenderCallback.EVENT.register((graphics, tickCounter) -> render(graphics));
		}
	}

	private static void render(GuiGraphics g) {
		if (!Profiler.overlayOn()) {
			return;
		}
		try {
			draw(g);
		} catch (Throwable t) {
			// never break the HUD because of the profiler
		}
	}

	private static void draw(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		TurboConfig cfg = TurboConfig.get();
		int lineH = font.lineHeight + 1;

		List<Profiler.Entry> ents = Profiler.topEntities();
		List<Profiler.Entry> parts = Profiler.topParticles();
		int lines = 6 + (ents.isEmpty() ? 0 : ents.size() + 1) + (parts.isEmpty() ? 0 : parts.size() + 1);
		int w = Math.max(GRAPH_W + 8, 190);
		int h = lines * lineH + GRAPH_H + 10;
		int x = cfg.profilerCorner == 1 ? g.guiWidth() - w - 4 : 4;
		int y = 4;
		g.fill(x, y, x + w, y + h, 0x98000000);

		int tx = x + 4;
		int ty = y + 4;
		double ema = FrameTimer.emaMs();
		double target = FrameTimeTuner.targetMs();
		g.drawString(font, String.format(Locale.ROOT, "FPS %.0f   %.1f ms   (target %.1f ms)",
			FrameTimer.fps(), ema, target), tx, ty, ema <= target ? 0xFF55FF55 : 0xFFFFAA00);
		ty += lineH;

		// frame-time graph: full height = twice the target, white line = target
		int n = FrameTimer.recent(GRAPH_W, buf);
		int gy = ty + GRAPH_H;
		g.fill(tx, ty, tx + GRAPH_W, gy, 0x55000000);
		for (int i = 0; i < n; i++) {
			float ms = buf[i];
			int bar = (int) Math.min(GRAPH_H, Math.max(1, ms / (2 * target) * GRAPH_H));
			int color = ms <= target ? 0xFF55FF55 : ms <= target * 1.5 ? 0xFFFFFF55 : 0xFFFF5555;
			int bx = tx + GRAPH_W - n + i;
			g.fill(bx, gy - bar, bx + 1, gy, color);
		}
		g.fill(tx, ty + GRAPH_H / 2, tx + GRAPH_W, ty + GRAPH_H / 2 + 1, 0xAAFFFFFF);
		ty += GRAPH_H + 3;

		g.drawString(font, String.format(Locale.ROOT, "Heap %d / %d MB (%d%%)%s", HeapMonitor.usedMb,
			HeapMonitor.maxMb, Math.round(HeapMonitor.usedPercent), HeapMonitor.pressure() ? "  LOW" : ""),
			tx, ty, HeapMonitor.pressure() ? 0xFFFF5555 : 0xFFFFFFFF);
		ty += lineH;
		String profile = ProfileManager.activeId() == null ? "none" : ProfileManager.activeId();
		g.drawString(font, "Profile " + profile + "   Tuner level " + FrameTimeTuner.level() + "/"
			+ FrameTimeTuner.MAX_LEVEL, tx, ty, 0xFFFFFFFF);
		ty += lineH;
		g.drawString(font, "Cull dist " + TurboRuntime.entityCullBlocks + "  LOD dist " + TurboRuntime.lodBlocks
			+ "  Particles/tick " + TurboRuntime.particleCap, tx, ty, 0xFFAAAAAA);
		ty += lineH;
		g.drawString(font, "Culled: entities " + EntityCuller.culledLastFrame + "  block ent. "
			+ BlockEntityCuller.culledLastFrame + "  LOD " + EntityLod.lodLastFrame, tx, ty, 0xFFAAAAAA);
		ty += lineH;
		g.drawString(font, "Chunk throttle " + (ChunkThrottle.isActive() ? "ACTIVE" : "idle")
			+ "  postponed " + ChunkThrottle.deferredLastFrame + "/frame", tx, ty, 0xFFAAAAAA);
		ty += lineH;

		if (!ents.isEmpty()) {
			g.drawString(font, "Entities (CPU ms/frame, avg count)", tx, ty, 0xFFFFD27F);
			ty += lineH;
			for (Profiler.Entry e : ents) {
				g.drawString(font, String.format(Locale.ROOT, " %-18s %.2f ms  x%.0f", trim(e.name()), e.ms(),
					e.count()), tx, ty, 0xFFFFFFFF);
				ty += lineH;
			}
		}
		if (!parts.isEmpty()) {
			g.drawString(font, "Particles (est. ms/tick, alive)", tx, ty, 0xFFFFD27F);
			ty += lineH;
			for (Profiler.Entry e : parts) {
				g.drawString(font, String.format(Locale.ROOT, " %-18s %.2f ms  x%.0f", trim(e.name()), e.ms(),
					e.count()), tx, ty, 0xFFFFFFFF);
				ty += lineH;
			}
		}
	}

	private static String trim(String s) {
		return s.length() > 18 ? s.substring(0, 17) + "." : s;
	}
}
