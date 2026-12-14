package com.petey.paid.mobile;

import com.petey.core.module.setting.StringListSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Touch list editor for {@link StringListSetting}: view, edit, remove and add entries. */
public final class StringListEditScreen extends Screen {
    private static final int ROW_H = 48;
    private static final int GAP = 4;
    private static final int HEADER_H = 30;
    private static final int FOOTER_H = ROW_H + 8;
    private static final int MAX_W = 420;
    private static final int COLOR_BG = 0xD0101014;

    private final Screen parent;
    private final StringListSetting setting;
    private int offset;

    public StringListEditScreen(Screen parent, StringListSetting setting) {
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
        return HEADER_H + GAP;
    }

    private int listBottom() {
        return this.height - FOOTER_H - GAP;
    }

    private int visibleRows() {
        return Math.max(1, (listBottom() - listTop() + GAP) / (ROW_H + GAP));
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        this.clearChildren();
        int count = setting.size();
        offset = Math.max(0, Math.min(offset, Math.max(0, count - visibleRows())));
        int x = contentLeft();
        int w = contentWidth();
        int removeW = Math.max(ROW_H, w / 4);
        int textW = w - removeW - GAP;
        for (int i = 0; i < visibleRows() && offset + i < count; i++) {
            int index = offset + i;
            int y = listTop() + i * (ROW_H + GAP);
            String value = setting.entry(index).get();
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(value.isEmpty() ? "(empty)" : value),
                    b -> new EditPrompt(index).open())
                    .dimensions(x, y, textW, ROW_H).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Remove"), b -> {
                setting.remove(index);
                rebuild();
            }).dimensions(x + textW + GAP, y, removeW, ROW_H).build());
        }

        int y = this.height - FOOTER_H;
        int third = (w - 2 * GAP) / 3;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Up"), b -> scroll(-visibleRows() + 1))
                .dimensions(x, y, third, ROW_H).build());
        ButtonWidget add = ButtonWidget.builder(Text.literal("+ Add"), b -> {
            if (setting.canAdd()) {
                this.client.setScreen(new TextInputScreen(this, "Add to " + setting.name(), "", 256,
                        value -> {
                            setting.addValue(value);
                            rebuild();
                        }));
            }
        }).dimensions(x + third + GAP, y, third, ROW_H).build();
        add.active = setting.canAdd();
        this.addDrawableChild(add);
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close())
                .dimensions(x + 2 * (third + GAP), y, w - 2 * (third + GAP), ROW_H).build());
    }

    private void scroll(int rows) {
        offset += rows;
        rebuild();
    }

    private final class EditPrompt {
        private final int index;

        EditPrompt(int index) {
            this.index = index;
        }

        void open() {
            String current = setting.entry(index).get();
            StringListEditScreen.this.client.setScreen(new TextInputScreen(
                    StringListEditScreen.this, setting.name(), current, 256, value -> {
                        setting.entry(index).set(value);
                        setting.edited();
                        rebuild();
                    }));
        }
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
        context.drawTextWithShadow(this.textRenderer, Text.literal(setting.name()), contentLeft() + 4, 10, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
