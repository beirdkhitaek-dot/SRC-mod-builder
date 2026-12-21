package dev.ferroe.hud;

import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.util.Colors;

/**
 * Shared soft wash used by HUD chips/panels (not ArrayList).
 * Top-left chips use {@link #CHIP_RADIUS} (Ferroe+ watermark). Other small panels use {@link #RADIUS}.
 */
public final class HudWash {
   public static final int FILL = Colors.withAlpha(Colors.rgb(8, 8, 18), 0.495F);
   /** Ferroe+ / top-left only (watermark, FPS, ping, coords). */
   public static final float CHIP_RADIUS = 6.0F;
   /** Other small panels (Spotify, weather, toasts) — slightly tighter than chips. */
   public static final float RADIUS = 4.0F;
   /** Region Map / large cards. */
   public static final float BIG_RADIUS = 6.0F;
   /** Keybinds / Staff list shells — barely under {@link #BIG_RADIUS}. */
   public static final float LIST_RADIUS = 5.5F;
   public static final float ROW_RADIUS = 5.0F;

   private HudWash() {}

   /** Top-left chip shell — same rounding as Ferroe+. */
   public static void chip(NVGRenderer vg, float x, float y, float w, float h) {
      panel(vg, x, y, w, h, CHIP_RADIUS);
   }

   public static void panel(NVGRenderer vg, float x, float y, float w, float h) {
      panel(vg, x, y, w, h, RADIUS);
   }

   public static void listPanel(NVGRenderer vg, float x, float y, float w, float h) {
      panel(vg, x, y, w, h, LIST_RADIUS);
   }

   public static void panel(NVGRenderer vg, float x, float y, float w, float h, float radius) {
      vg.rect(x, y, w, h, radius, FILL);
   }
}
