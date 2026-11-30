package com.pvpranked.mixin;

import com.pvpranked.FaithfulMace;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Player.class})
public abstract class ExplosionLogging2Mixin {
   @Inject(
      method = {"attack"},
      at = {@At("HEAD")}
   )
   private void logggyyyyyyyyy(Entity target, CallbackInfo ci) {
      Player thiscast = (Player)this;
      if (FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.info("Starting player attack with vel {}", thiscast.getDeltaMovement());
      }
   }

   @Inject(
      method = {"attack"},
      at = {@At("TAIL")}
   )
   private void logggyyyyyyyyy2(Entity target, CallbackInfo ci) {
      Player thiscast = (Player)this;
      if (FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.info("Ending player attack with vel {}", thiscast.getDeltaMovement());
      }
   }
}
