package com.petey.paid.mixin;


import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.SpawnerExtractorModule;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class ExtractorContinueAttackMixin {
   @Inject(
      method = {"handleBlockBreaking"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onHandleBlockBreaking(boolean var1, CallbackInfo var2) {
      if (SpawnerExtractorModule.isActivelyMining()) {
         var2.cancel();
      }
   }
}
