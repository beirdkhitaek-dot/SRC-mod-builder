package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import java.util.function.BooleanSupplier;

public class WatermarkHud extends HudComponent {
    private static final String TEXT = "Ferroe+";
    private static final float HEIGHT = 24.0F;
    private static final float RADIUS = HudWash.CHIP_RADIUS;
    private static final float PAD = 10.0F;
    private static final float FONT = 14.0F;
    private final ThemeManager themes;

    public WatermarkHud(ThemeManager themes, BooleanSupplier visible) {
        super("watermark", 0.006F, 0.01F, visible);
        this.themes = themes;
    }

    @Override
    public float measureWidth(NVGRenderer vg) {
        return PAD + vg.textWidth(TEXT, FONT) + PAD;
    }

    @Override
    public float measureHeight(NVGRenderer vg) {
        return HEIGHT;
    }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
        Theme theme = themes.current();
        float cy = y + h / 2.0F;
        float breathe = (float) (0.5 + 0.5 * Math.sin(System.nanoTime() / 8.0E8));
        int gradTop = Colors.lerp(theme.accentBright(), theme.accent(), breathe);
        int gradBottom = Colors.lerp(theme.accent(), theme.accentBright(), breathe);
        HudWash.chip(vg, x, y, w, h);
        vg.textGradient(TEXT, x + PAD, cy, FONT, gradTop, gradBottom);
    }
}
