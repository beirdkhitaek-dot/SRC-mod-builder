package dev.ferroe.gui.util;

import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;

/** Compact rectangular actions — sharp corners, not full pills. */
public final class UiButtons {

    public enum Style {
        PRIMARY,
        SECONDARY,
        DANGER
    }

    private static final float RADIUS = 4.0F;
    /** Horizontal padding inside label buttons so text never hugs the edges. */
    public static final float PAD_X = 16.0F;

    private UiButtons() {}

    public static float width(NVGRenderer vg, String label, float font) {
        return vg.textWidth(label, font) + PAD_X * 2.0F;
    }

    public static float width(NVGRenderer vg, String label, float font, float minW) {
        return Math.max(minW, width(vg, label, font));
    }

    public static void draw(
            NVGRenderer vg,
            Theme theme,
            float x,
            float y,
            float w,
            float h,
            String label,
            float font,
            Style style,
            boolean hover) {
        int accent = style == Style.DANGER ? Colors.rgb(239, 68, 68) : theme.accent();
        int accentBright = style == Style.DANGER ? Colors.rgb(248, 113, 113) : theme.accentBright();
        if (style == Style.PRIMARY || style == Style.DANGER) {
            vg.rect(x, y, w, h, RADIUS, Colors.withAlpha(hover ? accentBright : accent, hover ? 0.92F : 0.82F));
            vg.rectOutline(x, y, w, h, RADIUS, 1.0F, Colors.withAlpha(accentBright, hover ? 0.95F : 0.55F));
            vg.text(label, x + (w - vg.textWidth(label, font)) / 2.0F, y + h / 2.0F, font, Colors.rgb(255, 255, 255));
        } else {
            vg.rect(x, y, w, h, RADIUS, Colors.withAlpha(0xFFFFFFFF, hover ? 0.10F : 0.04F));
            vg.rectOutline(x, y, w, h, RADIUS, 1.0F, Colors.withAlpha(hover ? accentBright : accent, hover ? 0.65F : 0.28F));
            vg.text(
                    label,
                    x + (w - vg.textWidth(label, font)) / 2.0F,
                    y + h / 2.0F,
                    font,
                    hover ? theme.textPrimary() : theme.textMuted());
        }
    }
}
