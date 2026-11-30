package com.pvpranked.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.pvpranked.item.MaceItem;
import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Player.class})
public abstract class PlayerEntityAddMaceDamageMixin {
   @Inject(
      method = {"attack"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/enchantment/EnchantmentHelper;getKnockback(Lnet/minecraft/entity/LivingEntity;)I"
      )}
   )
   private void addMaceDamage(Entity target, CallbackInfo ci, @Local(ordinal = 0) LocalFloatRef f) {
      ItemStack itemStack = ((Player)this).getMainHandItem();
      Player thiscast = (Player)this;
      if (target instanceof LivingEntity && itemStack.getItem() instanceof MaceItem) {
         MaceItem item = (MaceItem)itemStack.getItem();
         DamageSource damageSource = Optional.ofNullable(item.getDamageSource(thiscast)).orElse(thiscast.damageSources().playerAttack(thiscast));
         float extra = ((MaceItem)itemStack.getItem()).getBonusAttackDamage(target, f.get(), damageSource);
         f.set(f.get() + extra);
      }
   }
}
