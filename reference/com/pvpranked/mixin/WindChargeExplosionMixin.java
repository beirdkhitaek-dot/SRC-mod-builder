package com.pvpranked.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pvpranked.entity.ModEntities;
import com.pvpranked.entity.WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Explosion.class})
public abstract class WindChargeExplosionMixin {
   @Shadow
   @Final
   private ExplosionDamageCalculator field_25400;
   @Shadow
   @Final
   @Nullable
   private Entity field_9185;

   @WrapOperation(
      method = {"collectBlocksAndDamageEntities"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/Entity;damage(Lnet/minecraft/entity/damage/DamageSource;F)Z"
      )}
   )
   private boolean useWindChargeExplosionDamageBehavior(Entity instance, DamageSource source, float amount, Operation<Boolean> original) {
      if (instance instanceof ServerPlayer player) {
         player.setCurrentExplosionImpactPos(player.position());
         player.setExplodedBy(this.field_9185);
         player.setIgnoreFallDamageFromCurrentExplosion(this.field_9185 != null && this.field_9185.getType() == ModEntities.WIND_CHARGE);
      }

      return this.field_25400 instanceof WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior
         ? false
         : (Boolean)original.call(new Object[]{instance, source, amount});
   }
}
