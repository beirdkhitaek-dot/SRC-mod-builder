package com.chukl.recorder.ui;

import com.chukl.recorder.Recorder;
import com.chukl.recorder.config.RecorderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Settings screen (Mod Menu, pause menu, F10 or /rec settings). Big buttons, plain words. */
public class RecorderScreen extends Screen {
    private final Screen parent;
    private final RecorderConfig cfg = RecorderConfig.get();
    private Button recBtn;

    public RecorderScreen(Screen parent) {
        super(Component.literal("Chukl Recorder"));
        this.parent = parent;
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    /** A button whose text is rebuilt after each click; the action changes the setting and saves it. */
    private void add(int x, int y, Supplier<String> label, Runnable click) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            click.run(); cfg.save(); b.setMessage(Component.literal(label.get()));
        }).bounds(x, y, 170, 20).build());
    }

    @Override
    protected void init() {
        int gap = 24;
        int lx = this.width / 2 - 174, rx = this.width / 2 + 4;
        int y = 44;

        recBtn = Button.builder(recLabel(), b -> { Recorder.toggle(); b.setMessage(recLabel()); })
            .bounds(this.width / 2 - 100, 18, 200, 22).build();
        addRenderableWidget(recBtn);

        add(lx, y, () -> "Video quality: " + cfg.quality.label, () -> cfg.quality = cfg.quality.next());
        add(rx, y, () -> "Video size: " + cfg.size.label, () -> cfg.size = cfg.size.next());
        y += gap;
        add(lx, y, () -> "Smoothness: " + cfg.fps + " fps", () -> cfg.fps = cfg.nextFps());
        add(rx, y, () -> "File type: " + (cfg.useMp4 ? "MP4 (best)" : "AVI (basic)"), () -> cfg.useMp4 = !cfg.useMp4);
        y += gap;
        add(lx, y, () -> "Record game sound: " + onOff(cfg.recordSound), () -> cfg.recordSound = !cfg.recordSound);
        add(rx, y, () -> "Copy to Movies: " + onOff(cfg.copyToMovies), () -> cfg.copyToMovies = !cfg.copyToMovies);
        y += gap;
        add(lx, y, () -> "Show REC dot: " + onOff(cfg.showRecordingDot), () -> cfg.showRecordingDot = !cfg.showRecordingDot);
        add(rx, y, () -> "Smooth game first: " + onOff(cfg.smoothGameplay), () -> cfg.smoothGameplay = !cfg.smoothGameplay);
        y += gap;
        add(lx, y, () -> "Stop when leaving world: " + onOff(cfg.stopWhenLeavingWorld), () -> cfg.stopWhenLeavingWorld = !cfg.stopWhenLeavingWorld);
        add(rx, y, () -> "Swap red/blue: " + onOff(cfg.swapRedBlue), () -> cfg.swapRedBlue = !cfg.swapRedBlue);
        y += gap;
        add(lx, y, () -> "Video result: " + (cfg.outputFps == 0 ? "same as recording" : cfg.outputFps + " fps (smooth)"), () -> cfg.outputFps = cfg.nextOutputFps());
        add(rx, y, () -> "Chat messages: " + onOff(cfg.showMessages), () -> cfg.showMessages = !cfg.showMessages);
        y += gap;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(this.width / 2 - 85, y, 170, 20).build());
    }

    private Component recLabel() {
        return Component.literal(Recorder.isRecording() ? "Stop recording" : "Start recording");
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int cx = this.width / 2;
        int y = this.height - 44;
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
