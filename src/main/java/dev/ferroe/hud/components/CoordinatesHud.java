package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;

/** Player XYZ position chip — individually movable like FPS / ping. */
public class CoordinatesHud extends HudComponent {
   private static final float HEIGHT = 18.0F;
   private static final float PAD_X = 7.0F;
   private static final float RADIUS = HudWash.CHIP_RADIUS;
   private static final float FONT_VALUE = 11.0F;

   private final ThemeManager themes;

   public CoordinatesHud(ThemeManager themes, BooleanSupplier visible) {
      super("coords", 0.095F, 0.038F, visible);
      this.themes = themes;
   }

   private static String formatCoords() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return "—, —, —";
      }
      return (int) Math.floor(mc.player.getX()) + ", "
            + (int) Math.floor(mc.player.getY()) + ", "
            + (int) Math.floor(mc.player.getZ());
   }

   @Override
   public float measureWidth(NVGRenderer vg) {
      return PAD_X + vg.textWidth(formatCoords(), FONT_VALUE) + PAD_X;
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
      vg.text(formatCoords(), x + PAD_X, cy, FONT_VALUE, theme.textPrimary());
   }
}
