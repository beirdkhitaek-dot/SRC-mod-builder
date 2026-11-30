package com.pvpranked.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ServerPlayerGameMode.class})
public abstract class ServerPlayInteractionManagerChangeGamemodeClearCurrentExplosionMixin {
   @Shadow
   @Final
   protected ServerPlayer field_14008;

   @Inject(
      method = {"changeGameMode"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/server/world/ServerWorld;updateSleepingPlayers()V",
         shift = Shift.AFTER
      )}
   )
   private void clearCurrentExplosion(GameType gameMode, CallbackInfoReturnable<Boolean> cir) {
      if (gameMode == GameType.CREATIVE) {
         this.field_14008.clearCurrentExplosion();
      }
   }
}
