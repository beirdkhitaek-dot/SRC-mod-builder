package com.petey.paid.mixin;


import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.ElytraWallBrake;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class ElyWallBrakeMixin {
   @Inject(
      method = {"travelGliding"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onTravelGliding(Vec3d var1, CallbackInfo var2) {
      if ((Object)this == MinecraftClient.getInstance().player) {
         if (ElytraWallBrake.shouldCancelGlide()) {
            var2.cancel();
         } else if (ElytraWallBrake.shouldZeroVelocity()) {
            ((LivingEntity)(Object)this).setVelocity(Vec3d.ZERO);
         }
      }
   }
}
