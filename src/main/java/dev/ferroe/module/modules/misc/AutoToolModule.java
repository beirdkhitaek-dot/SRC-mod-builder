package dev.ferroe.module.modules.misc;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.util.AutoToolHelper;
import net.minecraft.client.Minecraft;

/**
 * While you hold attack on a block, swaps to the best hotbar tool.
 * Switches back to your previous slot when you stop mining.
 */
public class AutoToolModule extends Module {

   public AutoToolModule() {
      super("Auto Tool", "Selects the best tool while mining and switches back when you stop", Category.MISC);
   }

   @Override
   public void onTick() {
      AutoToolHelper.tick(Minecraft.getInstance());
   }

   @Override
   protected void onDisable() {
      AutoToolHelper.reset();
   }
}
