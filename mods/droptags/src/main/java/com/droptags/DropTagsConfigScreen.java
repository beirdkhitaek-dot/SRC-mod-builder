package com.droptags;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Config screen opened from Mod Menu. Uses only vanilla widgets, so no extra config library is needed. */
public class DropTagsConfigScreen extends Screen {
    private final Screen parent;

    public DropTagsConfigScreen(Screen parent) {
        super(Component.literal("dropTags"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int w = 220;
        int x = cx - w / 2;
        int y = this.height / 6;
        int step = 24;

        addRenderableWidget(CycleButton.onOffBuilder(DropTagsConfig.enabled)
                .create(x, y, w, 20, Component.literal("Enabled"), (b, v) -> DropTagsConfig.enabled = v));
        y += step;

        addRenderableWidget(new DistanceSlider(x, y, w, 20));
        y += step;

        addRenderableWidget(CycleButton.onOffBuilder(DropTagsConfig.showCount)
                .create(x, y, w, 20, Component.literal("Show stack count"), (b, v) -> DropTagsConfig.showCount = v));
        y += step;

        addRenderableWidget(CycleButton.onOffBuilder(DropTagsConfig.colorByRarity)
                .create(x, y, w, 20, Component.literal("Color by rarity"), (b, v) -> DropTagsConfig.colorByRarity = v));
        y += step;

        EditBox filterBox = new EditBox(this.font, x, y, w, 20, Component.literal("Name filter"));
        filterBox.setMaxLength(120);
        filterBox.setValue(DropTagsConfig.filter);
        filterBox.setHint(Component.literal("Name filter, e.g. diamond, netherite (empty = all)"));
        filterBox.setResponder(s -> DropTagsConfig.filter = s.trim());
        addRenderableWidget(filterBox);
        y += step + 8;

        Button seed = Button.builder(Component.literal("Seed Analyzer: show world seed"), b -> SeedAnalyzer.run())
                .bounds(x, y, w, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        SeedAnalyzer.isAvailable()
                                ? "Prints your singleplayer world's seed to chat and copies it."
                                : "Only works inside a singleplayer world.")))
                .build();
        seed.active = SeedAnalyzer.isAvailable();
        addRenderableWidget(seed);
        y += step + 8;

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x, y, w, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Must run before super.render(), or only the vanilla blur shows and nothing else draws on top.
        this.renderBackground(graphics, mouseX, mouseY, delta);
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        DropTags.onConfigChanged();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    /** Slider for the tag range, 4 to 64 blocks. */
    private static class DistanceSlider extends AbstractSliderButton {
        DistanceSlider(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), (DropTagsConfig.maxDistance - 4) / 60.0);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal("Tag range: " + Math.round(4 + this.value * 60) + " blocks"));
        }

        @Override
        protected void applyValue() {
            DropTagsConfig.maxDistance = Math.round(4 + this.value * 60);
        }
    }
}
