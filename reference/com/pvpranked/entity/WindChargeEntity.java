package com.pvpranked.entity;

import com.pvpranked.ExplosionUtil;
import com.pvpranked.FaithfulMace;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.Vec3;

public class WindChargeEntity extends AbstractWindChargeEntity {
   private static final ExplosionDamageCalculator EXPLOSION_BEHAVIOR = new WindChargeNoDamageEntitiesCancelsFallDamageExplosionBehavior(1.22F);
   private static final float EXPLOSION_POWER = 1.2F;
   private static final float MAX_RENDER_DISTANCE_WHEN_NEWLY_SPAWNED = Mth.square(3.5F);
   private int deflectCooldown = 5;

   public WindChargeEntity(EntityType<? extends AbstractWindChargeEntity> entityType, Level world) {
      super(entityType, world);
   }

   public static WindChargeEntity create(Player player, Level world, double x, double y, double z) {
      return new WindChargeEntity(player, world, x, y, z);
   }

   private WindChargeEntity(Player player, Level world, double x, double y, double z) {
      super(ModEntities.WIND_CHARGE, world, player, x, y, z);
   }

   @Override
   public void tick() {
      super.tick();
      if (this.deflectCooldown > 0) {
         this.deflectCooldown--;
      }
   }

   public boolean hurt(DamageSource source, float amount) {
      if (this.isInvulnerableTo(source)) {
         return false;
      } else {
         this.markHurt();
         Entity entity = source.getEntity();
         if (entity != null) {
            if (!this.level().isClientSide && this.deflectCooldown <= 0) {
               Vec3 vec3d = entity.getLookAngle();
               this.setDeltaMovement(vec3d);
               this.xPower = vec3d.x * 0.1;
               this.yPower = vec3d.y * 0.1;
               this.zPower = vec3d.z * 0.1;
               this.setOwner(entity);
            }

            return true;
         } else {
            return false;
         }
      }
   }

   @Override
   protected void createExplosion(Vec3 pos) {
      if (this.level() instanceof ServerLevel) {
         ExplosionUtil.createExplosion(
            (ServerLevel)this.level(),
            this,
            null,
            EXPLOSION_BEHAVIOR,
            pos.x(),
            pos.y(),
            pos.z(),
            1.2F,
            false,
            ExplosionInteraction.NONE,
            FaithfulMace.GUST_EMITTER_SMALL,
            FaithfulMace.GUST_EMITTER_LARGE,
            BuiltInRegistries.SOUND_EVENT.wrapAsHolder(FaithfulMace.ENTITY_WIND_CHARGE_WIND_BURST_SOUND_EVENT)
         );
      }
   }

   public boolean shouldRenderAtSqrDistance(double distance) {
      return this.tickCount < 2 && distance < (double)MAX_RENDER_DISTANCE_WHEN_NEWLY_SPAWNED ? false : super.shouldRenderAtSqrDistance(distance);
   }

   protected float getEyeHeight(Pose pose, EntityDimensions dimensions) {
      return 0.0F;
   }
}
