package com.petey.paid.mobile;

import com.petey.core.module.setting.StringSetting;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/**
 * A touch-friendly text editor screen used in place of ImGui's text boxes.
 *
 * Works fine on PojavLauncher/Zalith: it's a plain vanilla {@link TextFieldWidget}, which opens the
 * device's own soft keyboard when tapped (same as a sign-in box or a world-rename box does).
 *
 * If the setting has presets, they're shown as one-tap buttons above the text field so the common
 * case (picking an item name, say) doesn't need typing at all.
 */
public final class TextInputScreen extends Screen {
    private static final int ROW_H = 48;
    private static final int GAP = 4;
    private static final int MAX_W = 420;
    private static final int COLOR_BG = 0xD0101014;

    private final Screen parent;
    private final String title;
    private final String initial;
    private final int maxLength;
    private final List<StringSetting.Preset> presets;
    private final Consumer<String> onConfirm;

    private TextFieldWidget field;

    public TextInputScreen(Screen parent, String title, String initial, int maxLength, Consumer<String> onConfirm) {
        this(parent, title, initial, maxLength, List.of(), onConfirm);
    }

    public TextInputScreen(Screen parent, String title, String initial, int maxLength,
                            List<StringSetting.Preset> presets, Consumer<String> onConfirm) {
        super(Text.literal(title));
        this.parent = parent;
        this.title = title;
        this.initial = initial == null ? "" : initial;
        this.maxLength = maxLength;
        this.presets = presets == null ? List.of() : presets;
        this.onConfirm = onConfirm;
    }

    private int contentLeft() {
        return (this.width - Math.min(this.width - 8, MAX_W)) / 2;
    }

    private int contentWidth() {
        return Math.min(this.width - 8, MAX_W);
    }

    @Override
    protected void init() {
        int x = contentLeft();
        int w = contentWidth();
        int y = 34;

        // one-tap presets first, so typing is only needed for a custom value
        int shown = Math.min(presets.size(), 6);
        for (int i = 0; i < shown; i++) {
            StringSetting.Preset p = presets.get(i);
            String label = p.label() != null && !p.label().isBlank() ? p.label() : p.value();
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> confirm(p.value()))
                    .dimensions(x, y, w, ROW_H).build());
            y += ROW_H + GAP;
        }
        if (presets.size() > shown) {
            ButtonWidget more = ButtonWidget.builder(Text.literal("(" + (presets.size() - shown) + " more on PC)"), b -> { })
                    .dimensions(x, y, w, ROW_H).build();
            more.active = false;
            this.addDrawableChild(more);
            y += ROW_H + GAP;
        }

        field = new TextFieldWidget(this.textRenderer, x, y, w, ROW_H, Text.literal(title));
        field.setMaxLength(Math.max(1, maxLength));
        field.setText(initial);
        this.addDrawableChild(field);
        this.setInitialFocus(field);
        y += ROW_H + GAP + 8;

        int half = (w - GAP) / 2;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close())
                .dimensions(x, y, half, ROW_H).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Confirm"), b -> confirm(field.getText()))
                .dimensions(x + half + GAP, y, w - half - GAP, ROW_H).build());
    }

    private void confirm(String value) {
        try {
            onConfirm.accept(value);
        } catch (Throwable ignored) {
            // a bad value must never crash the game
        }
        close();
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
        super.render(context, mouseX, mouseY, delta);
    }
}
