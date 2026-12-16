package dev.turbocraft.gui;

import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.EntityCuller;
import dev.turbocraft.core.Preset;
import dev.turbocraft.core.VideoTuner;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Self-contained config screen built from vanilla widgets (no Cloth Config needed).
 * Compact layout (tabs + two columns) so it fits small phone screens at high GUI scale.
 */
public class TurboConfigScreen extends Screen {
	private enum Tab {
		ENTITIES("Entities"), PARTICLES("Particles"), ADAPTIVE("Adaptive"), PRESETS("Presets"), MISC("Misc");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	private static final int ROW_H = 22;
	private static final int COL_W = 150;
	private static final int GAP = 10;
	private static Tab lastTab = Tab.ENTITIES;

	private final Screen parent;
	private Tab tab = lastTab;
	private String status = "";

	public TurboConfigScreen(Screen parent) {
		super(Component.literal("TurboCraft Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		TurboConfig cfg = TurboConfig.get();

		// ---- tab row ----
		int tabW = 60;
		int tabGap = 4;
		int tabsTotal = Tab.values().length * tabW + (Tab.values().length - 1) * tabGap;
		int tx = this.width / 2 - tabsTotal / 2;
		for (Tab t : Tab.values()) {
			Button b = Button.builder(Component.literal(t.label), btn -> {
				tab = t;
				lastTab = t;
				status = "";
				this.rebuildWidgets();
			}).bounds(tx, 24, tabW, 20).build();
			b.active = t != tab;
			this.addRenderableWidget(b);
			tx += tabW + tabGap;
		}

		// ---- tab content ----
		switch (tab) {
			case ENTITIES -> {
				add(0, toggle("Entity culling", () -> cfg.entityCulling, v -> cfg.entityCulling = v));
				add(1, toggle("Never cull players", () -> cfg.neverCullPlayers, v -> cfg.neverCullPlayers = v));
				add(2, slider("Entity dist", 16, 256, cfg.entityCullDistance, "m", v -> cfg.entityCullDistance = v));
				add(3, slider("Item dist", 8, 128, cfg.itemCullDistance, "m", v -> cfg.itemCullDistance = v));
			}
			case PARTICLES -> {
				add(0, toggle("Particle limiter", () -> cfg.particleLimiter, v -> cfg.particleLimiter = v));
				add(1, slider("Max / tick", 10, 1000, cfg.maxParticlesPerTick, "", v -> cfg.maxParticlesPerTick = v));
			}
			case ADAPTIVE -> {
				add(0, toggle("Adaptive render dist", () -> cfg.adaptiveRenderDistance, v -> cfg.adaptiveRenderDistance = v));
				add(1, slider("Target FPS", 20, 240, cfg.targetFps, "", v -> cfg.targetFps = v));
				add(2, slider("Min chunks", 2, 32, cfg.minRenderDistance, "", v -> cfg.minRenderDistance = v));
				add(3, slider("Max chunks", 2, 32, cfg.maxRenderDistance, "", v -> cfg.maxRenderDistance = v));
				add(4, slider("Interval", 2, 30, cfg.adaptiveIntervalSeconds, "s", v -> cfg.adaptiveIntervalSeconds = v));
			}
			case PRESETS -> {
				add(0, presetButton(Preset.POTATO));
				add(1, presetButton(Preset.BALANCED));
				add(2, presetButton(Preset.QUALITY));
				add(3, Button.builder(Component.literal("Reset TurboCraft"), b -> {
					TurboConfig.resetToDefaults();
					EntityCuller.refresh();
					status = "TurboCraft settings reset";
					this.rebuildWidgets();
				}).bounds(0, 0, COL_W, 20).build());
			}
			case MISC -> {
				add(0, toggle("TurboCraft enabled", () -> cfg.enabled, v -> cfg.enabled = v));
				add(1, toggle("GC on disconnect", () -> cfg.gcOnDisconnect, v -> cfg.gcOnDisconnect = v));
				add(2, toggle("Log mod compat", () -> cfg.logCompat, v -> cfg.logCompat = v));
			}
		}

		// ---- done ----
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
			.bounds(this.width / 2 - 100, this.height - 26, 200, 20).build());
	}

	private Button presetButton(Preset p) {
		return Button.builder(Component.literal(p.label + " preset"), b -> {
			VideoTuner.apply(p);
			status = "Applied " + p.label + " video settings";
		}).bounds(0, 0, COL_W, 20).build();
	}

	/** Places a widget in the two-column grid (index 0 = top-left, 1 = top-right, 2 = second row left, ...). */
	private void add(int index, net.minecraft.client.gui.components.AbstractWidget widget) {
		int col = index % 2;
		int row = index / 2;
		int x = this.width / 2 + (col == 0 ? -COL_W - GAP / 2 : GAP / 2);
		int y = 54 + row * ROW_H;
		widget.setX(x);
		widget.setY(y);
		widget.setWidth(COL_W);
		this.addRenderableWidget(widget);
	}

	private static Button toggle(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
		return Button.builder(toggleText(label, getter.getAsBoolean()), b -> {
			boolean value = !getter.getAsBoolean();
			setter.accept(value);
			b.setMessage(toggleText(label, value));
		}).bounds(0, 0, COL_W, 20).build();
	}

	private static Component toggleText(String label, boolean on) {
		return Component.literal(label + ": ")
			.append(Component.literal(on ? "ON" : "OFF").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	private static AbstractSliderButton slider(String label, int min, int max, int current, String suffix, IntConsumer setter) {
		return new IntSlider(label, min, max, current, suffix, setter);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		if (!status.isEmpty()) {
			graphics.drawCenteredString(this.font, Component.literal(status), this.width / 2, this.height - 38, 0xFF55FF55);
		}
	}

	@Override
	public void onClose() {
		TurboConfig.save();
		EntityCuller.refresh();
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}

	/** Integer slider with a live label. */
	private static final class IntSlider extends AbstractSliderButton {
		private final String label;
		private final int min;
		private final int max;
		private final String suffix;
		private final IntConsumer setter;

		IntSlider(String label, int min, int max, int current, String suffix, IntConsumer setter) {
			super(0, 0, COL_W, 20, Component.empty(), (current - min) / (double) (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.suffix = suffix;
			this.setter = setter;
			this.updateMessage();
		}

		private int currentValue() {
			return min + (int) Math.round(this.value * (max - min));
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Component.literal(label + ": " + currentValue() + suffix));
		}

		@Override
		protected void applyValue() {
			setter.accept(currentValue());
		}
	}
}
