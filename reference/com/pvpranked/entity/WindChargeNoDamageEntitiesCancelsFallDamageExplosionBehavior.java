package com.pvpranked.entity;

import net.minecraft.world.level.ExplosionDamageCalculator;

public class WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior extends ExplosionDamageCalculator {
   public final float knockbackMultiplier;

   public WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior() {
      this(1.0F);
   }

   public WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior(float knockbackMultiplier) {
      this.knockbackMultiplier = knockbackMultiplier;
   }
}
