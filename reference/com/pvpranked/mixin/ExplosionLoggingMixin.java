package com.pvpranked.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.pvpranked.FaithfulMace;
import com.pvpranked.entity.WindChargeEntity;
import com.pvpranked.entity.WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Explosion.class})
public abstract class ExplosionLoggingMixin {
   @Shadow
   @Final
   private double field_9195;
   @Shadow
   @Final
   private double field_9192;
   @Shadow
   @Final
   private double field_9189;
   @Shadow
   @Final
   private ExplosionDamageCalculator field_25400;

   @WrapOperation(
      at = {@At(
         value = "INVOKE",
         target = "Ljava/lang/Math;sqrt(D)D",
         ordinal = 1
      )},
      method = {"collectBlocksAndDamageEntities"}
   )
   private double logggy(double a, Operation<Double> original, @Local Entity entity) {
      double o = (Double)original.call(new Object[]{a});
      double e = entity.getX() - this.field_9195;
      double g = (entity instanceof PrimedTnt ? entity.getY() : entity.getEyeY()) - this.field_9192;
      double h = entity.getZ() - this.field_9189;
      if (entity instanceof ServerPlayer && FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER
            .info(
               "entity {} with pos {} (DIFF: {} {} {}) affected by explosion at {} {} {} giving result {}",
               new Object[]{entity, entity.position(), e, g, h, this.field_9195, this.field_9192, this.field_9189, o}
            );
      }

      return o;
   }

   @ModifyVariable(
      method = {"collectBlocksAndDamageEntities"},
      at = @At("STORE"),
      ordinal = 1
   )
   private Vec3 finalVelChangeLog(Vec3 vec3d2, @Local Entity entity) {
      if (FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.error("final vel change for entity {} is: INTERCEPT SUCCESS {}", entity, vec3d2);
      }

      return vec3d2;
   }

   @ModifyVariable(
      method = {"collectBlocksAndDamageEntities"},
      at = @At("STORE"),
      ordinal = 4
   )
   private double lookingForAA(double aa, @Local Entity entity) {
      if (entity instanceof ServerPlayer && FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.error("looking for AA in entity {} with val {}", entity, aa);
      }

      return aa;
   }

   @ModifyVariable(
      method = {"collectBlocksAndDamageEntities"},
      at = @At("STORE"),
      ordinal = 5
   )
   private double lookingForExposure(double aa, @Local Entity entity) {
      if (entity instanceof ServerPlayer && FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.error("looking for Exposure in entity {} with val {}", entity, aa);
      }

      return aa;
   }

   @ModifyVariable(
      method = {"collectBlocksAndDamageEntities"},
      at = @At("STORE"),
      ordinal = 6
   )
   private double lookingForAC(double ac, @Local Entity entity) {
      if (entity instanceof ServerPlayer && FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.error("looking for AC in entity {} with val {}", entity, ac);
      }

      if (this.field_25400 instanceof WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior) {
         return entity instanceof WindChargeEntity
            ? ac
            : ac * (double)((WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior)this.field_25400).knockbackMultiplier;
      } else {
         return ac;
      }
   }

   @WrapOperation(
      method = {"collectBlocksAndDamageEntities"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/enchantment/ProtectionEnchantment;transformExplosionKnockback(Lnet/minecraft/entity/LivingEntity;D)D"
      )}
   )
   private double ontransknockback(LivingEntity entity, double velocity, Operation<Double> original) {
      double result = (Double)original.call(new Object[]{entity, velocity});
      if (entity instanceof ServerPlayer && FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.error("prot changing knockback from {} to {}", velocity, result);
      }

      return result;
   }

   @WrapOperation(
      method = {"collectBlocksAndDamageEntities"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/Entity;setVelocity(Lnet/minecraft/util/math/Vec3d;)V"
      )}
   )
   private void logggy2(Entity entity, Vec3 velocity, Operation<Void> original) {
      Vec3 old = new Vec3(entity.getDeltaMovement().x, entity.getDeltaMovement().y, entity.getDeltaMovement().z);
      float MORE = 0.0F;
      if (entity instanceof ServerPlayer && FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER
            .info("using knockback of {} on vel {} for entity {}", new Object[]{velocity.subtract(old).add(0.0, (double)MORE, 0.0), old, entity});
      }

      original.call(new Object[]{entity, velocity.add(0.0, (double)MORE, 0.0)});
   }
}
