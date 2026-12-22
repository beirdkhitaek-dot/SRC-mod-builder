package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.SliderSetting;

/**
 * Krypton-style whole-number swing scale (1–20). Higher = faster / shorter swing.
 * Internally mapped to swing duration ticks (vanilla ≈ 6 at slider 15).
 */
public class SwingSpeedModule extends Module {
   public final SliderSetting speed = this.addSetting(
         new SliderSetting("Speed", "Swing scale (1 = slow, 15 ≈ vanilla, 20 = instant)", 5.0, 1.0, 20.0, 1.0));

   public SwingSpeedModule() {
      super("SwingSpeed", "Modifies hand swing animation speed (visual only)", Category.RENDER);
   }

   /**
    * How many ticks a swing lasts. Same curve as Krypton: 15 ≈ normal, 20 ≈ instant, 1 = long.
    */
   public int getSwingDuration() {
      float s = this.speed.getFloat();
      return Math.max(1, Math.round(24.0F - (s - 1.0F) * (23.0F / 19.0F)));
   }
}
