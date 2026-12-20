package com.chukl.quickescape.ui;

import com.chukl.quickescape.EscapeConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public class EscapeScreen extends Screen {
    private final Screen parent;
    private final EscapeConfig cfg = EscapeConfig.get();

    public EscapeScreen(Screen parent) {
        super(Component.literal("Quick Escape"));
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
        int gap = Math.max(21, Math.min(24, (this.height - 110) / 6));
        int lx = this.width / 2 - 174, rx = this.width / 2 + 4;
        int y = 44;
        EditBox cmd = new EditBox(this.font, lx, y, 170, 20, Component.literal("Command"));
        cmd.setMaxLength(100); cmd.setValue(cfg.command);
        cmd.setResponder(s -> { if (!s.isBlank()) { cfg.command = s.trim(); cfg.save(); } });
        addRenderableWidget(cmd);
        EditBox srv = new EditBox(this.font, rx, y, 170, 20, Component.literal("Server"));
        srv.setMaxLength(100); srv.setValue(cfg.serverContains);
        srv.setResponder(s -> { cfg.serverContains = s.trim(); cfg.save(); });
        addRenderableWidget(srv);
        y += gap + 12;
        add(lx, y, () -> "Quick Escape: " + onOff(cfg.enabled), () -> cfg.enabled = !cfg.enabled);
        add(rx, y, () -> "Lower view distance: " + onOff(cfg.lowerViewDistance), () -> cfg.lowerViewDistance = !cfg.lowerViewDistance);
        y += gap;
        add(lx, y, () -> "Retry every " + cfg.retrySeconds + " s", () -> cfg.retrySeconds = cfg.retrySeconds >= 10 ? 1 : cfg.retrySeconds + (cfg.retrySeconds < 4 ? 1 : 2));
        add(rx, y, () -> "Give up after " + cfg.maxTries + " tries", () -> cfg.maxTries = cfg.maxTries >= 30 ? 3 : cfg.maxTries + 3);
        y += gap;
        add(lx, y, () -> "First try after " + cfg.firstDelaySeconds + " s", () -> cfg.firstDelaySeconds = cfg.firstDelaySeconds >= 5 ? 0 : cfg.firstDelaySeconds + 1);
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(rx, y, 170, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int cx = this.width / 2;
        g.drawCenteredString(this.font, "Quick Escape", cx, 12, 0xFFFFFFFF);
        g.drawString(this.font, "Command (no slash)", this.width / 2 - 174, 32, 0xFFAAAAAA);
        g.drawString(this.font, "Only on servers containing", this.width / 2 + 4, 32, 0xFFAAAAAA);
        int y = this.height - 34;
        g.drawCenteredString(this.font, "Sent right after you join and retried until you moved away.", cx, y, 0xFFAAAAAA);
        g.drawCenteredString(this.font, "Keys: F6 escape now, F5 settings    Command: /escape", cx, y + 11, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        cfg.save();
        Minecraft.getInstance().setScreen(parent);
    }
}
