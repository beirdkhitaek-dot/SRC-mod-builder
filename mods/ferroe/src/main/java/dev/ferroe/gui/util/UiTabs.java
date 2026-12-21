package dev.ferroe.gui.util;

import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;

/** Underline tabs — flat text with an accent rule, not pill chips. */
public final class UiTabs {

    public record Layout(float x, float y, float w, float h) {}

    private UiTabs() {}

    public static Layout draw(
            NVGRenderer vg,
            Theme theme,
            float x,
            float y,
            String label,
            float fontSize,
            float padX,
            float height,
            boolean active,
            boolean hover) {
        float tw = vg.textWidth(label, fontSize) + padX * 2.0F;
        int textColor = active
                ? theme.textPrimary()
                : (hover ? theme.textPrimary() : theme.textMuted());
        vg.text(label, x + (tw - vg.textWidth(label, fontSize)) / 2.0F, y + height / 2.0F - 1.0F, fontSize, textColor);
        if (active) {
            float barW = Math.max(14.0F, vg.textWidth(label, fontSize) * 0.85F);
            float barX = x + (tw - barW) / 2.0F;
            vg.rect(barX, y + height - 3.0F, barW, 2.0F, 1.0F, theme.accentBright());
        } else if (hover) {
            float barW = Math.max(10.0F, vg.textWidth(label, fontSize) * 0.55F);
            float barX = x + (tw - barW) / 2.0F;
            vg.rect(barX, y + height - 3.0F, barW, 1.5F, 0.75F, Colors.withAlpha(theme.accent(), 0.55F));
        }
        return new Layout(x, y, tw, height);
    }
}
