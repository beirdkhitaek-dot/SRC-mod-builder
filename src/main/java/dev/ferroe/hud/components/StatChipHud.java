package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Single compact stat chip (FPS, ping, etc.) — individually movable and scalable. */
public class StatChipHud extends HudComponent {
   private static final float HEIGHT = 18.0F;
   private static final float PAD_X = 7.0F;
   private static final float RADIUS = HudWash.CHIP_RADIUS;
   private static final float FONT_LABEL = 8.0F;
   private static final float FONT_VALUE = 11.0F;
   private static final float LABEL_GAP = 3.0F;

   private final ThemeManager themes;
   private final String label;
   private final Supplier<String> value;

   public StatChipHud(String id, ThemeManager themes, String label, Supplier<String> value,
                      float defaultFx, float defaultFy, BooleanSupplier visible) {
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
      String val = currentValue();
      return PAD_X + vg.textWidth(label, FONT_LABEL) + LABEL_GAP + vg.textWidth(val, FONT_VALUE) + PAD_X;
   }

   @Override
   public float measureHeight(NVGRenderer vg) {
      return HEIGHT;
   }

    @Override
    public void render(NVGRenderer vg, float x, float y, float w, float h) {
        Theme theme = themes.current();
        float cy = y + h / 2.0F;
        HudWash.chip(vg, x, y, w, h);
        float tx = x + PAD_X;
        tx += vg.text(label, tx, cy, FONT_LABEL, Colors.withAlpha(theme.accentBright(), 0.88F));
        vg.text(currentValue(), tx + LABEL_GAP, cy, FONT_VALUE, theme.textPrimary());
    }
}
