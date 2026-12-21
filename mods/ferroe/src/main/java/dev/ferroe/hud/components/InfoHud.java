package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class InfoHud extends HudComponent {
    private static final float HEIGHT = 22.0F;
    private static final float FONT_SIZE = 13.0F;
    private static final float PAD_X = 9.0F;
    private final ThemeManager themes;
    private final String label;
    private final Supplier<String> value;

    public InfoHud(String id, ThemeManager themes, String label, Supplier<String> value, float defaultFx, float defaultFy, BooleanSupplier visible) {
        super(id, defaultFx, defaultFy, visible);
        this.themes = themes;
        this.label = label;
        this.value = value;
    }

    private String currentValue() {
        try {
            return value.get();
        } catch (Exception ignored) {
            return "?";
        }
    }

    @Override
    public float measureWidth(NVGRenderer vg) {
        return PAD_X + vg.textWidth(label, FONT_SIZE) + 5.0F + vg.textWidth(currentValue(), FONT_SIZE) + PAD_X;
    }

    @Override
    public float measureHeight(NVGRenderer vg) {
        return HEIGHT;
    }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
        Theme theme = themes.current();
        float cy = y + h / 2.0F;
        HudWash.panel(vg, x, y, w, h);
        float tx = x + PAD_X;
        tx += vg.text(label, tx, cy, FONT_SIZE, theme.accentBright());
        vg.text(currentValue(), tx + 5.0F, cy, FONT_SIZE, theme.textPrimary());
    }
}
