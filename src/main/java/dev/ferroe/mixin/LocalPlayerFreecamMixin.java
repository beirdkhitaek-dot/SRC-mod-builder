package dev.ferroe.mixin;

import dev.ferroe.module.modules.misc.FreecamModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LocalPlayer.class})
public abstract class LocalPlayerFreecamMixin {
   @Inject(
      method = {"aiStep"},
      at = {@At("HEAD")}
   )
   private void FerroeClient$freecamReapplyBeforeAiStep(CallbackInfo ci) {
      this.FerroeClient$reapply();
   }

   @Inject(
      method = {"sendPosition"},
      at = {@At("HEAD")}
   )
   private void FerroeClient$freecamReapplyBeforeSendPosition(CallbackInfo ci) {
      this.FerroeClient$reapply();
   }

   private void FerroeClient$reapply() {
      LocalPlayer self = (LocalPlayer)(Object)this;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == self) {
         FreecamModule f = FreecamModule.get();
         if (f != null && f.isActive()) {
            FreecamModule.reapplyBodyInput(mc);
         }
      }
   }
}
