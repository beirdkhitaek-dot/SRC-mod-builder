package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.render.JumpCircleRenderer;
import dev.ferroe.settings.SliderSetting;

/**
 * Fixed-size flat ground ring with a spinning Ferroe Client legend.
 * Fades out over a short duration — does not expand.
 */
public class JumpCirclesModule extends Module {
   public final SliderSetting maxRadius = addSetting(new SliderSetting(
         "Radius", "Ring size on the ground", 0.72, 0.45, 1.4, 0.05, "m"));
   public final SliderSetting opacity = addSetting(new SliderSetting(
         "Opacity", "Ring / text opacity", 90.0, 30.0, 100.0, 5.0, "%"));
   public final SliderSetting spinSpeed = addSetting(new SliderSetting(
         "Spin Speed", "How fast the legend rotates (1–3)", 1.0, 1.0, 3.0, 1.0));

   public JumpCirclesModule() {
      super("Jump Circles", "Three Ferroe Client labels on a flat ring when you jump", Category.RENDER);
   }

   @Override
   protected void onDisable() {
      JumpCircleRenderer.clear();
   }

   @Override
   public void onTick() {
      JumpCircleRenderer.tick(this);
   }
}
