package dev.ferroe.mixin;

import dev.ferroe.module.modules.misc.FreecamModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MouseHandler.class})
public abstract class MouseHandlerFreecamMixin {
   @Shadow
   private double accumulatedDX;
   @Shadow
   private double accumulatedDY;

   @Inject(
      method = {"turnPlayer"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void FerroeClient$freecamMouse(double d, CallbackInfo ci) {
      FreecamModule freecam = FreecamModule.get();
      if (freecam != null && freecam.isActive()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.screen == null) {
            // Same cube-curve as vanilla MouseHandler.turnPlayer — no freecam multiplier.
            double sensitivity = (Double)mc.options.sensitivity().get() * 0.6 + 0.2;
            double factor = sensitivity * sensitivity * sensitivity * (double)8.0F;
            double dx = this.accumulatedDX * factor;
            double dy = this.accumulatedDY * factor;
            float newYaw = freecam.getCurrentYaw() + (float)dx * 0.15F;
            float newPitch = freecam.getCurrentPitch() + (float)dy * 0.15F;
            freecam.setRotation(newYaw, newPitch);
            ci.cancel();
         }
      }
   }
}
