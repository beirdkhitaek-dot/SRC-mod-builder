package com.pvpranked.enchantments;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.Enchantment.Rarity;
import org.apache.commons.lang3.mutable.MutableFloat;

public class DensityEnchantment extends MaceEnchantment {
   protected DensityEnchantment() {
      super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
   }

   public void modifySmashDamagePerFallenBlock(
      ServerLevel world, int level, ItemStack stack, Entity user, DamageSource damageSource, MutableFloat smashDamagePerFallenBlock
   ) {
      smashDamagePerFallenBlock.add(0.5 * (double)level);
   }

   public int getMinCost(int level) {
      return 1;
   }

   public int getMaxLevel() {
      return 5;
   }

   public boolean checkCompatibility(Enchantment other) {
      return other instanceof BreachEnchantment ? false : super.checkCompatibility(other);
   }
}
