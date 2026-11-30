package com.pvpranked.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.pvpranked.PlayerEntityMaceInterface;
import com.pvpranked.enchantments.MaceEnchantmentHelperPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @WrapOperation(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(FFF)F"))
    private float faithfulmace$breach(float damage, float armor, float toughness, Operation<Float> original,
                                      @Local(argsOnly = true) DamageSource source) {
        return MaceEnchantmentHelperPort.damageAfterArmor((LivingEntity) (Object) this, damage, source, armor, toughness);
    }

    @Inject(method = "checkFallDamage", at = @At("HEAD"))
    private void faithfulmace$landing(double y, boolean onGround, BlockState state, BlockPos pos, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && onGround && player.fallDistance > 0.0F
                && ((PlayerEntityMaceInterface) player).faithfulmace$extraParticles()) {
            Vec3 at = pos.getCenter().add(0.0, 0.5, 0.0);
            int count = (int) Mth.clamp(50.0F * player.fallDistance, 0.0F, 200.0F);
            player.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, count, 0.3, 0.3, 0.3, 0.15);
            ((PlayerEntityMaceInterface) player).faithfulmace$setExtraParticles(false);
        }
    }
}
