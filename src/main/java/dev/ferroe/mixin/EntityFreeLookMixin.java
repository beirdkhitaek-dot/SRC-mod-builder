package dev.ferroe.mixin;

import dev.ferroe.module.modules.render.FreeLookModule;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Entity.class})
public class EntityFreeLookMixin {
   @Inject(
      method = {"turn(DD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void FerroeClient$freeLookTurn(double d, double e, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if ((Object)this == mc.player) {
         FreeLookModule freeLook = FreeLookModule.get();
         if (freeLook != null && freeLook.cameraMode()) {
            freeLook.addCameraLook(d, e);
            ci.cancel();
         }

      }
   }
}
