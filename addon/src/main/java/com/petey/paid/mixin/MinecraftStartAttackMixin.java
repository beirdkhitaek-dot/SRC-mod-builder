package com.petey.paid.mixin;


import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.SpawnerExtractorModule;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftStartAttackMixin {
   @Inject(
      method = {"doAttack"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onDoAttack(CallbackInfoReturnable<Boolean> var1) {
      if (SpawnerExtractorModule.isActivelyMining()) {
         var1.setReturnValue(false);
      }
   }
}
