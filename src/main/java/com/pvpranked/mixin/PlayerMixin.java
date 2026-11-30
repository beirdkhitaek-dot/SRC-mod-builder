package com.pvpranked.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.pvpranked.PlayerEntityMaceInterface;
import com.pvpranked.item.MaceItem;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin implements PlayerEntityMaceInterface {
    @Unique private Vec3 faithfulmace$pos;
    @Unique private boolean faithfulmace$ignore;
    @Unique private boolean faithfulmace$particles;

    @Override public void faithfulmace$clear() { faithfulmace$pos = null; faithfulmace$ignore = false; }
    @Override public Vec3 faithfulmace$impactPos() { return faithfulmace$pos; }
    @Override public void faithfulmace$setImpactPos(Vec3 pos) { faithfulmace$pos = pos; }
    @Override public boolean faithfulmace$ignoreFall() { return faithfulmace$ignore; }
    @Override public void faithfulmace$setIgnoreFall(boolean value) { faithfulmace$ignore = value; }
    @Override public boolean faithfulmace$extraParticles() { return faithfulmace$particles; }
    @Override public void faithfulmace$setExtraParticles(boolean value) { faithfulmace$particles = value; }

    @Inject(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getKnockbackBonus(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private void faithfulmace$bonus(Entity target, CallbackInfo ci, @Local(ordinal = 0) LocalFloatRef damage) {
        Player self = (Player) (Object) this;
        if (target instanceof LivingEntity && self.getMainHandItem().getItem() instanceof MaceItem mace) {
            damage.set(damage.get() + mace.bonusDamage(self, target));
        }
    }

    @WrapOperation(method = "causeFallDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;causeFallDamage(FFLnet/minecraft/world/damagesource/DamageSource;)Z"))
    private boolean faithfulmace$fall(Player self, float distance, float multiplier, DamageSource source, Operation<Boolean> original) {
        float remaining = distance;
        if (faithfulmace$pos != null && faithfulmace$ignore) {
            remaining = Math.min(distance, (float) (faithfulmace$pos.y - self.getY()));
            faithfulmace$clear();
        }
        if (remaining > 0.0F && original.call(self, remaining, multiplier, source)) {
            faithfulmace$clear();
            return true;
        }
        return false;
    }

    @Inject(method = "makeStuckInBlock", at = @At("TAIL"))
    private void faithfulmace$stuck(BlockState state, Vec3 multiplier, CallbackInfo ci) {
        faithfulmace$clear();
    }
}
