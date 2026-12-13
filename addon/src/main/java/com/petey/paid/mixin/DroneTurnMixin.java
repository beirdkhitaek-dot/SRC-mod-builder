package com.petey.paid.mixin;


import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.DroneCameraController;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class DroneTurnMixin {
   @Inject(
      method = {"changeLookDirection"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onChangeLookDirection(double var1, double var3, CallbackInfo var5) {
      if ((Object)this == MinecraftClient.getInstance().player && DroneCameraController.onMouseLook(var1, var3)) {
         var5.cancel();
      }
   }
}
