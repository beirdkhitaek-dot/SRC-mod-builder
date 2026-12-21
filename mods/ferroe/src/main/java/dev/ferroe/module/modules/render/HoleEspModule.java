package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.render.HoleEspRenderer;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.Colors;

public class HoleEspModule extends Module {
   public static final int COLOR_1X1 = Colors.rgb(239, 68, 68);
   public static final int COLOR_3X1 = Colors.rgb(255, 210, 64);

   public final ModeSetting mode = addSetting(new ModeSetting(
         "Mode", "Which drill-hole footprints to mark", "Both", "1x1", "3x1", "Both"));
   public final SliderSetting minDepth = addSetting(new SliderSetting(
         "Min Depth", "Minimum vertical air blocks to flag a drill shaft", 8.0, 3.0, 64.0, 1.0, " blocks"));
   public final BooleanSetting tracers = addSetting(new BooleanSetting(
         "Tracers", "Draw lines from the crosshair to each hole", false));

   public HoleEspModule() {
      super("Hole ESP", "Marks vertical amethyst-drill shafts on Donut SMP", Category.RENDER);
   }

   public boolean wants1x1() {
      return mode.is("1x1") || mode.is("Both");
   }

   public boolean wants3x1() {
      return mode.is("3x1") || mode.is("Both");
   }

   @Override
   protected void onEnable() {
      HoleEspRenderer.forceScan(this);
   }

   public void onTick() {
      HoleEspRenderer.scan(this);
   }

   @Override
   protected void onDisable() {
      HoleEspRenderer.clear();
   }
}
