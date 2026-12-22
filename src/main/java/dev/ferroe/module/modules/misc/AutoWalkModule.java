package dev.ferroe.module.modules.misc;

import dev.ferroe.module.modules.donut.dig.BaseFinderMovement;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.ModeSetting;

public class AutoWalkModule extends Module {
   public final ModeSetting direction = (ModeSetting)this.addSetting(new ModeSetting("Direction", "The direction to walk.", "Forwards", new String[]{"Forwards", "Backwards", "Left", "Right"}));

   public AutoWalkModule() {
      super("Auto Walk", "Automatically walks forward.", Category.MISC);
   }

   protected void onDisable() {
      this.release(net.minecraft.client.Minecraft.getInstance());
   }

   public void onTick() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         this.release(mc);
         BaseFinderMovement.Locomotion loc = locomotionForDirection((String)this.direction.get());
         BaseFinderMovement.apply(mc, loc);
      } else {
         this.release(mc);
      }
   }

   private static BaseFinderMovement.Locomotion locomotionForDirection(String dirName) {
      return switch (dirName) {
         case "Backwards" -> new BaseFinderMovement.Locomotion(false, true, false, false, false, false, false);
         case "Left" -> new BaseFinderMovement.Locomotion(false, false, true, false, false, false, false);
         case "Right" -> new BaseFinderMovement.Locomotion(false, false, false, true, false, false, false);
         default -> new BaseFinderMovement.Locomotion(true, false, false, false, false, false, false);
      };
   }

   private void release(net.minecraft.client.Minecraft mc) {
      BaseFinderMovement.release(mc);
   }
}
