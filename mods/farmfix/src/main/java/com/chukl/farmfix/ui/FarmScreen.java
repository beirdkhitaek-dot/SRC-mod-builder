package com.chukl.farmfix.ui;

import com.chukl.farmfix.FarmFix;
import com.chukl.farmfix.config.FarmConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Settings screen (Mod Menu, pause menu, F7 or /farmfix settings). Big buttons, plain words. */
public class FarmScreen extends Screen {
    private final Screen parent;
    private final FarmConfig cfg = FarmConfig.get();

    public FarmScreen(Screen parent) {
        super(Component.literal("Farm Fix"));
        this.parent = parent;
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    private void add(int x, int y, Supplier<String> label, Runnable click) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            click.run(); cfg.save(); b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 170, 20).build());
    }

    @Override
    protected void init() {
        int gap = Math.max(21, Math.min(24, (this.height - 110) / 7));
        int lx = this.width / 2 - 174, rx = this.width / 2 + 4;
        int y = 36;
        add(lx, y, () -> "Farm Fix: " + onOff(cfg.enabled), () -> cfg.enabled = !cfg.enabled);
        add(rx, y, () -> "Strength: " + cfg.strength.label, () -> cfg.strength = cfg.strength.next());
        y += gap;
        add(lx, y, () -> "Starts by itself: " + onOff(cfg.autoMode), () -> cfg.autoMode = !cfg.autoMode);
        add(rx, y, () -> "Starts at " + cfg.autoThreshold + " entities", () -> cfg.autoThreshold = cfg.nextThreshold());
        y += gap;
        add(lx, y, () -> "Force farm mode: " + onOff(cfg.manualOn), () -> cfg.manualOn = !cfg.manualOn);
        add(rx, y, () -> "Skip far item physics: " + onOff(cfg.skipFarTicks), () -> cfg.skipFarTicks = !cfg.skipFarTicks);
        y += gap;
        add(lx, y, () -> "Thin out particles: " + onOff(cfg.thinParticles), () -> cfg.thinParticles = !cfg.thinParticles);
        add(rx, y, () -> "Hide far chests/signs: " + onOff(cfg.hideFarBlockEntities), () -> cfg.hideFarBlockEntities = !cfg.hideFarBlockEntities);
        y += gap;
        add(lx, y, () -> "Hide far mobs too: " + onOff(cfg.hideFarMobs), () -> cfg.hideFarMobs = !cfg.hideFarMobs);
        add(rx, y, () -> "Limit far sounds: " + onOff(cfg.limitSounds), () -> cfg.limitSounds = !cfg.limitSounds);
        y += gap;
        add(lx, y, () -> "Slow far chunk updates: " + onOff(cfg.slowFarChunks), () -> cfg.slowFarChunks = !cfg.slowFarChunks);
        add(rx, y, () -> "Auto lower view distance: " + onOff(cfg.autoRenderDistance), () -> cfg.autoRenderDistance = !cfg.autoRenderDistance);
        y += gap;
        add(lx, y, () -> "Show status text: " + onOff(cfg.showStatus), () -> cfg.showStatus = !cfg.showStatus);
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(rx, y, 170, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int cx = this.width / 2;
        g.drawCenteredString(this.font, "Farm Fix", cx, 14, 0xFFFFFFFF);
        int y = this.height - 46;
        g.drawCenteredString(this.font, "Right now: " + (FarmFix.active ? "ON" : "off") + " - " + FarmFix.entityCount + " entities, "
            + FarmFix.hiddenLastFrame + " hidden, " + FarmFix.sectionsDelayed + " chunk updates delayed, FPS " + FarmFix.fpsNow, cx, y, 0xFFFFFFFF);
        g.drawCenteredString(this.font, "Still lagging? Set Strength to Strong or Extreme and turn on Hide far mobs.", cx, y + 11, 0xFFAAAAAA);
        g.drawCenteredString(this.font, "Keys: F8 farm mode on/off, F7 settings    Command: /farmfix", cx, y + 22, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        cfg.save();
        Minecraft.getInstance().setScreen(parent);
    }
}
