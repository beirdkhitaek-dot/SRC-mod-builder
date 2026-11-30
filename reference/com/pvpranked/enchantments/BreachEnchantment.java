package com.pvpranked.enchantments;

import com.pvpranked.FaithfulMace;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.Enchantment.Rarity;
import org.apache.commons.lang3.mutable.MutableFloat;

public class BreachEnchantment extends MaceEnchantment {
   protected BreachEnchantment() {
      super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
   }

   public void modifyArmorEffectiveness(ServerLevel world, int level, ItemStack stack, Entity user, DamageSource damageSource, MutableFloat armorEffectiveness) {
      if (FaithfulMace.superfluousLogging()) {
         FaithfulMace.MOGGER.info("modifying {}", -0.15 * (double)level);
      }

      armorEffectiveness.add(-0.15 * (double)level);
   }

   public int getMinCost(int level) {
      return 1;
   }

   public int getMaxLevel() {
      return 4;
   }

   public boolean checkCompatibility(Enchantment other) {
      return other instanceof DensityEnchantment ? false : super.checkCompatibility(other);
   }
}
