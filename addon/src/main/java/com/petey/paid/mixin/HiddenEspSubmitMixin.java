package com.petey.paid.mixin;


import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.HiddenEspModule;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class HiddenEspSubmitMixin {
   @Inject(
      method = {"pushEntityRenders"},
      at = {@At("TAIL")},
      require = 0
   )
   private void onPushEntityRendersTail(MatrixStack var1, WorldRenderState var2, OrderedRenderCommandQueue var3, CallbackInfo var4) {
      HiddenEspModule.submitBlockModels(var1, var3);
   }
}
