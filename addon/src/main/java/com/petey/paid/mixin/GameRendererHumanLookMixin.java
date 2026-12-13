package com.petey.paid.mixin;


import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.TunnelFlyModule;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererHumanLookMixin {
   @Inject(
      method = {"render"},
      at = {@At("HEAD")},
      require = 0
   )
   private void onRenderHead(RenderTickCounter var1, boolean var2, CallbackInfo var3) {
      try {
         TunnelFlyModule.interpolateHumanLook(var1.getTickProgress(true));
      } catch (RuntimeException var5) {
      }
   }
}
