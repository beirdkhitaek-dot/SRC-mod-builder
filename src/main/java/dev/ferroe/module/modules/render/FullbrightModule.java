package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.SliderSetting;

public class FullbrightModule extends Module {
   public final SliderSetting gamma = (SliderSetting)this.addSetting(new SliderSetting("Gamma", "Brightness boost", (double)12.0F, (double)1.0F, (double)15.0F, (double)1.0F));

   public FullbrightModule() {
      super("FullBright", "Maximum brightness everywhere", Category.RENDER);
   }
}
