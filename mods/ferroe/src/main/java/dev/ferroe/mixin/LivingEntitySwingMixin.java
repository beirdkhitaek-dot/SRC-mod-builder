package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public class LivingEntitySwingMixin {
   @ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
   private int ferroeclient$swingSpeed(int original) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (Minecraft.getInstance().player != self) {
         return original;
      }
      ModuleManager modules = FerroeClient.modules();
      if (modules != null && modules.swingSpeed != null && modules.swingSpeed.isEnabled()) {
         return modules.swingSpeed.getSwingDuration();
      }
      return original;
   }
}
