package com.pvpranked.mixin.client;

import com.pvpranked.FaithfulMace;
import com.pvpranked.MaceClientUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin({LevelRenderer.class})
public abstract class MaceSmashWorldEventMixin {
   @Shadow
   @Nullable
   private ClientLevel field_4085;

   @Inject(
      method = {"processWorldEvent"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void checkForMaceWorldEvent(int eventId, BlockPos pos, int data, CallbackInfo ci) {
      if (eventId == 2013) {
         if (this.field_4085 == null) {
            FaithfulMace.MOGGER.error("World was null when receiving mace smash world event? passing error...");
         }

         MaceClientUtil.spawnSmashAttackParticles(this.field_4085, pos, data);
         ci.cancel();
      }
   }
}
