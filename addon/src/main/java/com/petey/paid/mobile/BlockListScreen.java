package com.petey.paid.mobile;

import com.petey.core.config.ModuleConfigStore;
import com.petey.core.module.setting.BlockColorListSetting;
import com.petey.core.module.setting.BlockColorListSetting.BlockEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Touch list editor for {@link BlockColorListSetting} (per-block / per-entity ESP lists).
 *
 * Which blocks are on and their tracer flag work exactly like on PC. Per-block colour editing is
 * supported too (tap "Color"); it writes straight into the entry's array and marks the config
 * dirty the same way {@link com.petey.core.module.setting.Setting#notifyChanged()} would, since
 * mutating the shared array in place doesn't go through that method itself.
 */
public final class BlockListScreen extends Screen {
    private static final int ROW_H = 48;
    private static final int GAP = 4;
    private static final int HEADER_H = 30;
    private static final int FOOTER_H = ROW_H + 8;
    private static final int MAX_W = 460;
    private static final int COLOR_BG = 0xD0101014;

    private final Screen parent;
    private final BlockColorListSetting setting;
    private int offset;
    private String filter = "";

    public BlockListScreen(Screen parent, BlockColorListSetting setting) {
        super(Text.literal(setting.name()));
        this.parent = parent;
        this.setting = setting;
    }

    private int contentLeft() {
        return (this.width - Math.min(this.width - 8, MAX_W)) / 2;
    }

    private int contentWidth() {
        return Math.min(this.width - 8, MAX_W);
    }

    private int listTop() {
        return HEADER_H + ROW_H + 2 * GAP;
    }

    private int listBottom() {
        return this.height - FOOTER_H - GAP;
    }

    private int visibleRows() {
        return Math.max(1, (listBottom() - listTop() + GAP) / (ROW_H + GAP));
    }

    private List<BlockEntry> filtered() {
        List<BlockEntry> all = setting.entries();
        if (filter.isBlank()) {
            return all;
        }
        String needle = filter.toLowerCase();
        List<BlockEntry> out = new ArrayList<>();
        for (BlockEntry e : all) {
            if (e.displayName().toLowerCase().contains(needle) || e.id().toLowerCase().contains(needle)) {
                out.add(e);
            }
        }
        return out;
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        this.clearChildren();
        int x = contentLeft();
        int w = contentWidth();
        int y = HEADER_H;

        String filterLabel = filter.isBlank() ? "Filter: (all " + setting.noun() + ")" : "Filter: " + filter;
        this.addDrawableChild(ButtonWidget.builder(Text.literal(filterLabel), b ->
                this.client.setScreen(new TextInputScreen(this, "Filter " + setting.noun(), filter, 64, value -> {
                    filter = value == null ? "" : value;
                    offset = 0;
                    rebuild();
                })))
                .dimensions(x, y, w, ROW_H).build());

        List<BlockEntry> list = filtered();
        offset = Math.max(0, Math.min(offset, Math.max(0, list.size() - visibleRows())));

        boolean showColor = !setting.colorsHidden();
        int onW = Math.max(ROW_H, w / 5);
        int tracerW = Math.max(ROW_H, w / 5);
        int colorW = showColor ? Math.max(ROW_H, w / 5) : 0;
        int nameW = w - onW - tracerW - colorW - (showColor ? 3 : 2) * GAP;

        for (int i = 0; i < visibleRows() && offset + i < list.size(); i++) {
            BlockEntry e = list.get(offset + i);
            int ry = listTop() + i * (ROW_H + GAP);
            int cx = x;
            ButtonWidget name = ButtonWidget.builder(Text.literal(e.displayName()), b -> { }).dimensions(cx, ry, nameW, ROW_H).build();
            name.active = false;
            this.addDrawableChild(name);
            cx += nameW + GAP;

            this.addDrawableChild(ButtonWidget.builder(Text.literal(e.enabled().get() ? "ON" : "OFF"), b -> {
                if (e.enabled().get()) {
                    setting.deselect(e);
                } else {
                    setting.select(e);
                }
                rebuild();
            }).dimensions(cx, ry, onW, ROW_H).build());
            cx += onW + GAP;

            this.addDrawableChild(ButtonWidget.builder(Text.literal(e.tracerEnabled().get() ? "Line" : "No line"), b -> {
                boolean next = !e.tracerEnabled().get();
                e.tracerEnabled().set(next);
                ModuleConfigStore.getInstance().markDirty();
                rebuild();
            }).dimensions(cx, ry, tracerW, ROW_H).build());
            cx += tracerW + GAP;

            if (showColor) {
                this.addDrawableChild(ButtonWidget.builder(Text.literal("Color"), b ->
                        this.client.setScreen(new ColorPickerScreen(this, e.displayName(),
                                () -> BlockColorListSetting.rgbaToArgb(e.color()),
                                argb -> {
                                    writeArgb(e.color(), argb);
                                    ModuleConfigStore.getInstance().markDirty();
                                },
                                true)))
                        .dimensions(cx, ry, colorW, ROW_H).build());
            }
        }

        int y2 = this.height - FOOTER_H;
        int third = (w - 2 * GAP) / 3;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Up"), b -> scroll(-visibleRows() + 1))
                .dimensions(x, y2, third, ROW_H).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Down"), b -> scroll(visibleRows() - 1))
                .dimensions(x + third + GAP, y2, third, ROW_H).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close())
                .dimensions(x + 2 * (third + GAP), y2, w - 2 * (third + GAP), ROW_H).build());
    }

    private static void writeArgb(float[] rgba, int argb) {
        rgba[0] = ((argb >> 16) & 0xFF) / 255.0F;
        rgba[1] = ((argb >> 8) & 0xFF) / 255.0F;
        rgba[2] = (argb & 0xFF) / 255.0F;
        rgba[3] = ((argb >>> 24) & 0xFF) / 255.0F;
    }

    private void scroll(int rows) {
        offset += rows;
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
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            scroll(verticalAmount > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, COLOR_BG);
        context.drawTextWithShadow(this.textRenderer, Text.literal(setting.name()), contentLeft() + 4, 10, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
