package com.pvpranked.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Environment(EnvType.CLIENT)
@Mixin({AbstractHurtingProjectile.class})
public abstract class AllowNoParticleForWindChargeMixin {
   @WrapOperation(
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
      )},
      method = {"tick"}
   )
   private void init(
      Level instance, ParticleOptions parameters, double x, double y, double z, double velocityX, double velocityY, double velocityZ, Operation<Void> original
   ) {
      if (parameters != null) {
         original.call(new Object[]{instance, parameters, x, y, z, velocityX, velocityY, velocityZ});
      }
   }
}
