package dev.ferroe.module.modules.misc;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.ModeSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;

public class CoordSnapperModule extends Module {
   public final ModeSetting format = (ModeSetting)this.addSetting(new ModeSetting("Format", "Clipboard format.", "X Y Z", new String[]{"X Y Z", "JSON", "Command"}));
   public final ModeSetting target = (ModeSetting)this.addSetting(new ModeSetting("Target", "Which coordinates to copy.", "Looked-at Block", new String[]{"Looked-at Block", "Player"}));
   public final KeybindSetting copyKey = (KeybindSetting)this.addSetting(new KeybindSetting("Copy Key", "Press to copy the coordinates.", org.lwjgl.glfw.GLFW.GLFW_KEY_C));
   public final BooleanSetting notify = (BooleanSetting)this.addSetting(new BooleanSetting("Notify", "Show a confirmation when copied.", true));
   private String lastCopied = "";

   public CoordSnapperModule() {
      super("Cord Snapper", "Copies looked-at coordinates with one key.", Category.MISC);
   }

   public String lastCopied() {
      return this.lastCopied;
   }

   public boolean onKeyPress(int keyCode) {
      if (!this.copyKey.matches(keyCode)) {
         return false;
      } else {
         this.snap();
         return true;
      }
   }

   private void snap() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player != null) {
         net.minecraft.core.BlockPos pos = this.resolvePos(mc);
         if (pos == null) {
            if ((Boolean)this.notify.get()) {
               FerroeClient.notifications().pushModuleAlert("CoordSnapper \u00b7 no block in view");
            }

         } else {
            String var4 = (String)this.format.get();
            byte var5 = -1;
            switch (var4.hashCode()) {
               case -1679919317:
                  if (var4.equals("Command")) {
                     var5 = 1;
                  }
                  break;
               case 2286824:
                  if (var4.equals("JSON")) {
                     var5 = 0;
                  }
            }

            String var10000;
            switch (var5) {
               case 0 -> var10000 = "{\"x\": " + pos.getX() + ", \"y\": " + pos.getY() + ", \"z\": " + pos.getZ() + "}";
               case 1 -> var10000 = "/tp " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
               default -> var10000 = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            }

            String text = var10000;
            mc.keyboardHandler.setClipboard(text);
            this.lastCopied = text;
            if ((Boolean)this.notify.get()) {
               FerroeClient.notifications().pushModuleAlert("Copied · " + text);
            }

         }
      }
   }

   private net.minecraft.core.BlockPos resolvePos(net.minecraft.client.Minecraft mc) {
      if (this.target.is("Player")) {
         return mc.player.blockPosition();
      } else {
         net.minecraft.world.phys.HitResult hit = mc.hitResult;
         if (hit instanceof net.minecraft.world.phys.BlockHitResult) {
            net.minecraft.world.phys.BlockHitResult block = (net.minecraft.world.phys.BlockHitResult)hit;
            if (hit.getType() == HitResult.Type.BLOCK) {
               return block.getBlockPos();
            }
         }

         return null;
      }
   }
}
