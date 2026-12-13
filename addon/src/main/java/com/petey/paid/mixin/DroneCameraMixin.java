package com.petey.paid.mixin;


import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.DroneCameraController;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class DroneCameraMixin {
   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @Shadow
   protected abstract void setPos(double var1, double var3, double var5);

   @Inject(
      method = {"update"},
      at = {@At("RETURN")},
      order = 1200
   )
   private void onCameraUpdate(World var1, Entity var2, boolean var3, boolean var4, float var5, CallbackInfo var6) {
      if (var3 && DroneCameraController.updateCamera(var1, var2, var5)) {
         this.setRotation(DroneCameraController.cameraYaw, DroneCameraController.cameraPitch);
         this.setPos(DroneCameraController.cameraX, DroneCameraController.cameraY, DroneCameraController.cameraZ);
      }
   }
}
