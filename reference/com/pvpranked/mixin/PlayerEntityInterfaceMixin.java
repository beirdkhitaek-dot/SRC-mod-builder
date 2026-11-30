package com.pvpranked.mixin;

import com.pvpranked.PlayerEntityMaceInterface;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({Player.class})
public abstract class PlayerEntityInterfaceMixin implements PlayerEntityMaceInterface {
   @Unique
   @Nullable
   public Vec3 currentExplosionImpactPos;
   @Unique
   @Nullable
   public Entity explodedBy;
   @Unique
   private boolean ignoreFallDamageFromCurrentExplosion;
   @Unique
   private int currentExplosionResetGraceTime;
   @Unique
   private boolean spawnExtraParticlesOnFall;

   @Override
   public boolean hasLandedInFluid() {
      Player thiscast = (Player)this;
      boolean isInFluid = thiscast.isInWaterOrBubble() || thiscast.isInLava();
      return thiscast.getDeltaMovement().y() < 1.0E-5F && isInFluid;
   }

   @Override
   public void clearCurrentExplosion() {
      this.currentExplosionResetGraceTime = 0;
      this.explodedBy = null;
      this.currentExplosionImpactPos = null;
      this.ignoreFallDamageFromCurrentExplosion = false;
   }

   @Override
   public void tryClearCurrentExplosion() {
      if (this.currentExplosionResetGraceTime == 0) {
         this.clearCurrentExplosion();
      }
   }

   @Override
   public void setCurrentExplosionImpactPos(Vec3 newVal) {
      this.currentExplosionImpactPos = newVal;
   }

   @Override
   public Vec3 currentExplosionImpactPos() {
      return this.currentExplosionImpactPos;
   }

   @Override
   public void setExplodedBy(Entity newVal) {
      this.explodedBy = newVal;
   }

   @Override
   public Entity explodedBy() {
      return this.explodedBy;
   }

   @Override
   public void setIgnoreFallDamageFromCurrentExplosion(boolean newVal) {
      this.ignoreFallDamageFromCurrentExplosion = newVal;
   }

   @Override
   public boolean ignoreFallDamageFromCurrentExplosion() {
      return this.ignoreFallDamageFromCurrentExplosion;
   }

   @Override
   public void setCurrentExplosionResetGraceTime(int newVal) {
      this.currentExplosionResetGraceTime = newVal;
   }

   @Override
   public int currentExplosionResetGraceTime() {
      return this.currentExplosionResetGraceTime;
   }

   @Override
   public void setSpawnExtraParticlesOnFall(boolean newVal) {
      this.spawnExtraParticlesOnFall = newVal;
   }

   @Override
   public boolean spawnExtraParticlesOnFall() {
      return this.spawnExtraParticlesOnFall;
   }
}
