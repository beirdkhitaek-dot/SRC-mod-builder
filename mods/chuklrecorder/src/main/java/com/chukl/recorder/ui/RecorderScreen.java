package com.chukl.recorder.ui;

import com.chukl.recorder.Recorder;
import com.chukl.recorder.config.RecorderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Settings screen (opened from Mod Menu, the pause menu, F10 or /rec settings). Big buttons, plain words. */
public class RecorderScreen extends Screen {
    private final Screen parent;
    private final RecorderConfig cfg = RecorderConfig.get();
    private Button recBtn;

    public RecorderScreen(Screen parent) {
        super(Component.literal("Recorder"));
        this.parent = parent;
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    @Override
    protected void init() {
        int cw = 170, ch = 20, gap = 24;
        int lx = this.width / 2 - cw - 4, rx = this.width / 2 + 4;
        int y = 44;

        recBtn = Button.builder(recLabel(), b -> { Recorder.toggle(); b.setMessage(recLabel()); })
            .bounds(this.width / 2 - 100, 18, 200, 22).build();
        addRenderableWidget(recBtn);

        addRenderableWidget(Button.builder(Component.literal("Video quality: " + cfg.quality.label), b -> {
            cfg.quality = cfg.quality.next(); b.setMessage(Component.literal("Video quality: " + cfg.quality.label)); cfg.save();
        }).bounds(lx, y, cw, ch).build());

        addRenderableWidget(Button.builder(Component.literal("Video size: " + cfg.size.label), b -> {
            cfg.size = cfg.size.next(); b.setMessage(Component.literal("Video size: " + cfg.size.label)); cfg.save();
        }).bounds(rx, y, cw, ch).build());
        y += gap;

        addRenderableWidget(Button.builder(Component.literal("Smoothness: " + cfg.fps + " fps"), b -> {
            cfg.fps = cfg.nextFps(); b.setMessage(Component.literal("Smoothness: " + cfg.fps + " fps")); cfg.save();
        }).bounds(lx, y, cw, ch).build());

        addRenderableWidget(Button.builder(Component.literal("Show REC dot: " + onOff(cfg.showRecordingDot)), b -> {
            cfg.showRecordingDot = !cfg.showRecordingDot; b.setMessage(Component.literal("Show REC dot: " + onOff(cfg.showRecordingDot))); cfg.save();
        }).bounds(rx, y, cw, ch).build());
        y += gap;

        addRenderableWidget(Button.builder(Component.literal("Stop when leaving world: " + onOff(cfg.stopWhenLeavingWorld)), b -> {
            cfg.stopWhenLeavingWorld = !cfg.stopWhenLeavingWorld; b.setMessage(Component.literal("Stop when leaving world: " + onOff(cfg.stopWhenLeavingWorld))); cfg.save();
        }).bounds(lx, y, cw, ch).build());

        addRenderableWidget(Button.builder(Component.literal("Make MP4 after: " + onOff(cfg.convertToMp4)), b -> {
            cfg.convertToMp4 = !cfg.convertToMp4; b.setMessage(Component.literal("Make MP4 after: " + onOff(cfg.convertToMp4))); cfg.save();
        }).bounds(rx, y, cw, ch).build());
        y += gap;

        addRenderableWidget(Button.builder(Component.literal("Smooth game first: " + onOff(cfg.smoothGameplay)), b -> {
            cfg.smoothGameplay = !cfg.smoothGameplay; b.setMessage(Component.literal("Smooth game first: " + onOff(cfg.smoothGameplay))); cfg.save();
        }).bounds(lx, y, cw, ch).build());

        addRenderableWidget(Button.builder(Component.literal("Swap red/blue: " + onOff(cfg.swapRedBlue)), b -> {
            cfg.swapRedBlue = !cfg.swapRedBlue; b.setMessage(Component.literal("Swap red/blue: " + onOff(cfg.swapRedBlue))); cfg.save();
        }).bounds(rx, y, cw, ch).build());
        y += gap;

        addRenderableWidget(Button.builder(Component.literal("Chat messages: " + onOff(cfg.showMessages)), b -> {
            cfg.showMessages = !cfg.showMessages; b.setMessage(Component.literal("Chat messages: " + onOff(cfg.showMessages))); cfg.save();
        }).bounds(lx, y, cw, ch).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
            .bounds(rx, y, cw, ch).build());
    }

    private Component recLabel() {
        return Component.literal(Recorder.isRecording() ? "Stop recording" : "Start recording");
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int cx = this.width / 2;
        int y = this.height - 54;
        g.drawCenteredString(this.font, "Videos are saved in: " + Recorder.recordingsDir().getName() + "/ (inside your instance folder)", cx, y, 0xFFFFFFFF);
        g.drawCenteredString(this.font, "Game lags? Keep Smooth game first ON or pick Half size. Wrong colors? Turn Swap red/blue ON.", cx, y + 11, 0xFFAAAAAA);
        g.drawCenteredString(this.font, "Chat command: /rec    Keys: F9 start/stop, F10 settings", cx, y + 22, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        cfg.save();
        Minecraft.getInstance().setScreen(parent);
    }
}
