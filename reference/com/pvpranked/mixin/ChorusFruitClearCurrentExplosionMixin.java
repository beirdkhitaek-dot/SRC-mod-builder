package com.pvpranked.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ChorusFruitItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ChorusFruitItem.class})
public abstract class ChorusFruitClearCurrentExplosionMixin {
   @Inject(
      method = {"finishUsing"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;playSound(Lnet/minecraft/sound/SoundEvent;FF)V",
         shift = Shift.AFTER
      )}
   )
   private void clearCurrentExplosion(ItemStack stack, Level world, LivingEntity user, CallbackInfoReturnable<ItemStack> cir) {
      if (user instanceof Player playerEntity) {
         playerEntity.clearCurrentExplosion();
      }
   }
}
