package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;

public class TargetHudModule extends Module {
   public final BooleanSetting playersOnly = addSetting(new BooleanSetting(
         "Players Only", "Only show the HUD for other players", true));
   public final BooleanSetting showDistance = addSetting(new BooleanSetting(
         "Distance", "Show distance to the target", true));
   public final BooleanSetting showHealthText = addSetting(new BooleanSetting(
         "Health Text", "Show numeric health next to the bar", true));
   public final SliderSetting range = addSetting(new SliderSetting(
         "Range", "Ignore targets farther than this", 24.0, 6.0, 64.0, 1.0, "m"));

   public TargetHudModule() {
      super("Target HUD", "ClickGUI-styled card for your current combat target", Category.RENDER);
   }
}
