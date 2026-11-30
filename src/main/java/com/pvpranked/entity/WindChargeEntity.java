package com.pvpranked.entity;

import com.pvpranked.ExplosionUtil;
import com.pvpranked.FaithfulMace;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

public class WindChargeEntity extends AbstractHurtingProjectile {
    private static final WindExplosionCalculator CALCULATOR = new WindExplosionCalculator(1.22F);
    private int deflectCooldown = 5;

    public WindChargeEntity(EntityType<? extends WindChargeEntity> type, Level level) {
        super(type, level);
    }

    public WindChargeEntity(LivingEntity owner, Level level, double x, double y, double z) {
        super(FaithfulMace.WIND_CHARGE.get(), x, y, z, 0.0, 0.0, 0.0, level);
        this.setOwner(owner);
        this.xPower = 0.0;
        this.yPower = 0.0;
        this.zPower = 0.0;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected AABB makeBoundingBox() {
        double half = this.getType().getDimensions().width / 2.0F;
        double height = this.getType().getDimensions().height;
        Vec3 p = this.position();
        return new AABB(p.x - half, p.y - 0.15F, p.z - half, p.x + half, p.y - 0.15F + height, p.z + half);
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return !(other instanceof WindChargeEntity) && super.canCollideWith(other);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof WindChargeEntity) && entity.getType() != EntityType.END_CRYSTAL && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel) {
            LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
            Entity target = result.getEntity();
            if (owner != null) owner.setLastHurtMob(target);
            DamageSource source = new DamageSource(this.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(FaithfulMace.MACE_SMASH), this, owner);
            if (target.hurt(source, 1.0F) && target instanceof LivingEntity living && owner != null) {
                EnchantmentHelper.doPostDamageEffects(owner, living);
            }
            explode(this.position());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            Vec3 offset = Vec3.atLowerCornerOf(result.getDirection().getNormal()).scale(0.25);
            explode(result.getLocation().add(offset));
            this.discard();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) this.discard();
    }

    private void explode(Vec3 pos) {
        if (this.level() instanceof ServerLevel level) {
            ExplosionUtil.windExplosion(level, this, CALCULATOR, pos, 1.2F);
        }
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide && this.getBlockY() > this.level().getMaxBuildHeight() + 29) {
            explode(this.position());
            this.discard();
            return;
        }
        super.tick();
        if (deflectCooldown > 0) deflectCooldown--;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) return false;
        this.markHurt();
        Entity entity = source.getEntity();
        if (entity == null) return false;
        if (!this.level().isClientSide && deflectCooldown <= 0) {
            Vec3 look = entity.getLookAngle();
            this.setDeltaMovement(look);
            this.xPower = look.x * 0.1;
            this.yPower = look.y * 0.1;
            this.zPower = look.z * 0.1;
            this.setOwner(entity);
        }
        return true;
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }

    @Override
    public boolean isInWater() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return null;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return !(this.tickCount < 2 && distance < 12.25) && super.shouldRenderAtSqrDistance(distance);
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.0F;
    }
}
