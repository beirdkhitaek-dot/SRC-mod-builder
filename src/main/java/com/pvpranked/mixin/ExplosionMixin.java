package com.pvpranked.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pvpranked.FaithfulMace;
import com.pvpranked.PlayerEntityMaceInterface;
import com.pvpranked.entity.WindChargeEntity;
import com.pvpranked.entity.WindExplosionCalculator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Shadow @Final private ExplosionDamageCalculator damageCalculator;
    @Shadow @Final private Entity source;

    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean faithfulmace$noDamage(Entity entity, DamageSource damage, float amount, Operation<Boolean> original) {
        if (entity instanceof ServerPlayer player) {
            PlayerEntityMaceInterface data = (PlayerEntityMaceInterface) player;
            data.faithfulmace$setImpactPos(player.position());
            data.faithfulmace$setIgnoreFall(this.source != null && this.source.getType() == FaithfulMace.WIND_CHARGE.get());
        }
        return !(this.damageCalculator instanceof WindExplosionCalculator) && original.call(entity, damage, amount);
    }

    // Damage is already cancelled for wind explosions, so scaling exposure only scales knockback.
    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Explosion;getSeenPercent(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;)F"))
    private float faithfulmace$knockback(Vec3 center, Entity entity, Operation<Float> original) {
        float seen = original.call(center, entity);
        if (this.damageCalculator instanceof WindExplosionCalculator wind && !(entity instanceof WindChargeEntity)) {
            return seen * wind.knockbackMultiplier;
        }
        return seen;
    }
}
