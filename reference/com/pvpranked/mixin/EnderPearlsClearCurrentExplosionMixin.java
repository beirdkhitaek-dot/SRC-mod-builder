package com.pvpranked.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.pvpranked.MaceUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ThrownEnderpearl.class})
public abstract class EnderPearlsClearCurrentExplosionMixin {
   @Inject(
      method = {"onCollision"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/Entity;onLanding()V",
         ordinal = 0,
         shift = Shift.AFTER
      )}
   )
   private void clearCurrentExplosion(HitResult hitResult, CallbackInfo ci, @Local Entity entity) {
      ServerPlayer serverPlayerEntity;
      try {
         serverPlayerEntity = (ServerPlayer)entity;
      } catch (ClassCastException var6) {
         throw new RuntimeException(
            MaceUtil.format(
               "Entity {} was not a ServerPlayerEntity in EnderPearlEntity.onCollision mixin, even though we were in an if block that guarantees that it is?",
               entity
            )
         );
      }

      serverPlayerEntity.clearCurrentExplosion();
   }
}
