package com.petey.paid.mobile;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Touch-friendly stand-in for ImGui's colour picker.
 *
 * A grid of one-tap preset swatches covers the common case; four +/- rows (same style as a
 * NumberSetting row) give full control over red/green/blue/alpha for anything the presets miss.
 */
public final class ColorPickerScreen extends Screen {
    private static final int ROW_H = 48;
    private static final int GAP = 4;
    private static final int MAX_W = 420;
    private static final int COLOR_BG = 0xD0101014;

    private static final Object[][] PRESETS = {
            {"White", 0xFFFFFFFF}, {"Black", 0xFF000000}, {"Red", 0xFFFF0000}, {"Green", 0xFF00FF00},
            {"Blue", 0xFF0000FF}, {"Yellow", 0xFFFFFF00}, {"Magenta", 0xFFFF00FF}, {"Cyan", 0xFF00FFFF},
            {"Orange", 0xFFFFA500}, {"Purple", 0xFF800080}, {"Gray", 0xFF808080}, {"Spring", 0xFF00FF80}
    };

    private final Screen parent;
    private final String title;
    private final IntSupplier getArgb;
    private final IntConsumer setArgb;
    private final boolean hasAlpha;

    public ColorPickerScreen(Screen parent, String title, IntSupplier getArgb, IntConsumer setArgb, boolean hasAlpha) {
        super(Text.literal(title));
        this.parent = parent;
        this.title = title;
        this.getArgb = getArgb;
        this.setArgb = setArgb;
        this.hasAlpha = hasAlpha;
    }

    private int contentLeft() {
        return (this.width - Math.min(this.width - 8, MAX_W)) / 2;
    }

    private int contentWidth() {
        return Math.min(this.width - 8, MAX_W);
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        this.clearChildren();
        int x = contentLeft();
        int w = contentWidth();
        int y = 34;

        int cols = 3;
        int swatchW = (w - (cols - 1) * GAP) / cols;
        int swatchH = 36;
        for (int i = 0; i < PRESETS.length; i++) {
            String label = (String) PRESETS[i][0];
            int argb = (Integer) PRESETS[i][1];
            int cx = x + (i % cols) * (swatchW + GAP);
            int cy = y + (i / cols) * (swatchH + GAP);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> apply(keepAlpha(argb)))
                    .dimensions(cx, cy, swatchW, swatchH).build());
        }
        y += ((PRESETS.length + cols - 1) / cols) * (swatchH + GAP) + 8;

        y = channelRow(x, y, w, "R", 16);
        y = channelRow(x, y, w, "G", 8);
        y = channelRow(x, y, w, "B", 0);
        if (hasAlpha) {
            y = channelRow(x, y, w, "A", 24);
        }
        y += 4;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(x, y, w, ROW_H).build());
    }

    private int channelRow(int x, int y, int w, String label, int shift) {
        int side = ROW_H + 16;
        int mask = 0xFF << shift;
        int current = (getArgb.getAsInt() >>> shift) & 0xFF;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            int v = Math.max(0, current - 8);
            apply(replace(getArgb.getAsInt(), shift, v));
        }).dimensions(x, y, side, ROW_H).build());
        ButtonWidget mid = ButtonWidget.builder(Text.literal(label + ": " + current), b -> { })
                .dimensions(x + side + GAP, y, w - 2 * (side + GAP), ROW_H).build();
        mid.active = false;
        this.addDrawableChild(mid);
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            int v = Math.min(255, current + 8);
            apply(replace(getArgb.getAsInt(), shift, v));
        }).dimensions(x + w - side, y, side, ROW_H).build());
        return y + ROW_H + GAP;
    }

    private static int replace(int argb, int shift, int value) {
        int mask = ~(0xFF << shift);
        return (argb & mask) | ((value & 0xFF) << shift);
    }

    private int keepAlpha(int presetArgb) {
        int alpha = hasAlpha ? (getArgb.getAsInt() >>> 24) & 0xFF : 0xFF;
        return (alpha << 24) | (presetArgb & 0xFFFFFF);
    }

    private void apply(int argb) {
        try {
            setArgb.accept(argb);
        } catch (Throwable ignored) {
        }
        rebuild();
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, COLOR_BG);
        context.drawTextWithShadow(this.textRenderer, Text.literal(title), contentLeft() + 4, 10, 0xFFFFFFFF);
        // live preview swatch of the current colour, next to the title
        int previewSize = 16;
        int px = contentLeft() + contentWidth() - previewSize - 4;
        int py = 6;
        context.fill(px - 1, py - 1, px + previewSize + 1, py + previewSize + 1, 0xFFFFFFFF);
        context.fill(px, py, px + previewSize, py + previewSize, getArgb.getAsInt() | 0xFF000000);
        super.render(context, mouseX, mouseY, delta);
    }
}
