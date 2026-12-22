package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.module.modules.misc.WeatherNotifierModule;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.ThemeManager;

/**
 * Weather HUD is toast-only now (via {@link WeatherNotifierModule} → notifications).
 * Kept as a no-op placement stub so old configs don't break.
 */
public class WeatherHud extends HudComponent {
    public WeatherHud(WeatherNotifierModule module, ThemeManager themes) {
        super("weather", 0.988F, 0.036F, () -> false);
    }

    @Override
    public float measureWidth(NVGRenderer vg) {
        return 1.0F;
    }

    @Override
    public float measureHeight(NVGRenderer vg) {
        return 1.0F;
    }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
    }
}
