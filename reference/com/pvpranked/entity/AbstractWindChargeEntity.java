package com.pvpranked.entity;

import com.pvpranked.FaithfulMace;
import java.util.function.BiPredicate;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractWindChargeEntity extends AbstractHurtingProjectile implements ItemSupplier {
   public AbstractWindChargeEntity(EntityType<? extends AbstractWindChargeEntity> entityType, Level world) {
      super(entityType, world);
      this.xPower = 0.0;
      this.yPower = 0.0;
      this.zPower = 0.0;
   }

   public AbstractWindChargeEntity(EntityType<? extends AbstractWindChargeEntity> type, Level world, Entity owner, double x, double y, double z) {
      super(type, x, y, z, 0.0, 0.0, 0.0, world);
      this.setOwner(owner);
      this.xPower = 0.0;
      this.yPower = 0.0;
      this.zPower = 0.0;
   }

   AbstractWindChargeEntity(EntityType<? extends AbstractWindChargeEntity> entityType, double d, double e, double f, Vec3 vec3d, Level world) {
      super(entityType, d, e, f, vec3d.x, vec3d.y, vec3d.z, world);
      this.xPower = 0.0;
      this.yPower = 0.0;
      this.zPower = 0.0;
   }

   public AABB makeBoundingBox() {
      Vec3 pos = this.position();
      float f = this.getType().getDimensions().width / 2.0F;
      float g = this.getType().getDimensions().height;
      float h = 0.15F;
      return new AABB(pos.x - (double)f, pos.y - 0.15F, pos.z - (double)f, pos.x + (double)f, pos.y - 0.15F + (double)g, pos.z + (double)f);
   }

   public boolean canCollideWith(Entity other) {
      return other instanceof AbstractWindChargeEntity ? false : super.canCollideWith(other);
   }

   protected boolean canHitEntity(Entity entity) {
      if (entity instanceof AbstractWindChargeEntity) {
         return false;
      } else {
         return entity.getType() == EntityType.END_CRYSTAL ? false : super.canHitEntity(entity);
      }
   }

   protected void onHitEntity(EntityHitResult entityHitResult) {
      super.onHitEntity(entityHitResult);
      if (this.level() instanceof ServerLevel serverWorld) {
         LivingEntity livingEntity2 = this.getOwner() instanceof LivingEntity livingEntity ? livingEntity : null;
         Entity entity = entityHitResult.getEntity();
         if (livingEntity2 != null) {
            livingEntity2.setLastHurtMob(entity);
         }

         DamageSource damageSource = this.damageSources().source(FaithfulMace.MACE_SMASH, this, livingEntity2);
         if (entity.hurt(damageSource, 1.0F) && entity instanceof LivingEntity livingEntity3) {
            EnchantmentHelper.doPostDamageEffects(livingEntity2, livingEntity3);
         }

         this.createExplosion(this.position());
      }
   }

   public void push(double deltaX, double deltaY, double deltaZ) {
   }

   protected abstract void createExplosion(Vec3 var1);

   protected boolean despawnOnContactWith(AbstractWindChargeEntity windChargeEntity, BlockState blockState) {
      for (BiPredicate<AbstractWindChargeEntity, BlockState> shouldDespawnChecker : FaithfulMace.ALL_CONDITIONS_THAT_CAN_MAKE_WIND_CHARGE_DESPAWN_ON_BLOCK_IMPACT) {
         if (shouldDespawnChecker.test(windChargeEntity, blockState)) {
            return true;
         }
      }

      return false;
   }

   protected void onHitBlock(BlockHitResult blockHitResult) {
      super.onHitBlock(blockHitResult);
      if (!this.level().isClientSide) {
         BlockState blockState = this.level().getBlockState(blockHitResult.getBlockPos());
         if (!this.despawnOnContactWith(this, blockState)) {
            Vec3i vec3i = blockHitResult.getDirection().getNormal();
            Vec3 vec3d = Vec3.atLowerCornerOf(vec3i).multiply(0.25, 0.25, 0.25);
            Vec3 vec3d2 = blockHitResult.getLocation().add(vec3d);
            this.createExplosion(vec3d2);
            this.discard();
         }
      }
   }

   protected void onHit(HitResult hitResult) {
      super.onHit(hitResult);
      if (!this.level().isClientSide) {
         this.discard();
      }
   }

   protected boolean shouldBurn() {
      return false;
   }

   public ItemStack getItem() {
      return ItemStack.EMPTY;
   }

   protected float getInertia() {
      return 1.0F;
   }

   public boolean isInWater() {
      return false;
   }

   @Nullable
   protected ParticleOptions getTrailParticle() {
      return null;
   }

   public void tick() {
      int topYInclusive = this.level().getMinBuildHeight() + this.level().getHeight() - 1;
      if (!this.level().isClientSide && this.getBlockY() > topYInclusive + 30) {
         this.createExplosion(this.position());
         this.discard();
      } else {
         super.tick();
      }
   }
}
