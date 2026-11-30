package com.pvpranked;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.apache.commons.lang3.mutable.MutableFloat;

public interface EnchantmentSmashDamageInterface {
   default void modifySmashDamagePerFallenBlock(
      ServerLevel world, int level, ItemStack stack, Entity user, DamageSource damageSource, MutableFloat smashDamagePerFallenBlock
   ) {
   }

   default void modifyArmorEffectiveness(ServerLevel world, int level, ItemStack stack, Entity user, DamageSource damageSource, MutableFloat mutableFloat) {
   }
}
