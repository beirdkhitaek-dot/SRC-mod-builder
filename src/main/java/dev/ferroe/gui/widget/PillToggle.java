package dev.ferroe.gui.widget;

import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.util.Colors;

/** Flat minimal toggle — no glow, no gradient borders. */
public final class PillToggle {
   public static final float WIDTH = 20.0F;
   public static final float HEIGHT = 10.0F;
   private static final float RADIUS = HEIGHT * 0.5F;
   private static final float KNOB_R = 3.25F;
   private static final float PAD = 1.25F;

   private PillToggle() {
   }

   public static void render(NVGRenderer vg, float rowRightX, float centerY, float t, Theme theme) {
      float x = rowRightX - WIDTH;
      float y = centerY - HEIGHT * 0.5F;

      vg.save();
      vg.alpha(1.0F);

      int track = Colors.lerp(theme.toggleTrackOff(), theme.toggleTrackOn(), t);
      vg.rect(x, y, WIDTH, HEIGHT, RADIUS, track);
      vg.rectOutline(x, y, WIDTH, HEIGHT, RADIUS, 0.55F, Colors.withAlpha(theme.border(), 0.85F));

      float travel = WIDTH - KNOB_R * 2.0F - PAD * 2.0F;
      float knobCx = x + PAD + KNOB_R + travel * t;
      int knobColor = Colors.lerp(theme.toggleKnobOff(), theme.toggleKnobOn(), t);
      vg.circle(knobCx, centerY, KNOB_R, knobColor);

      vg.restore();
   }
}
