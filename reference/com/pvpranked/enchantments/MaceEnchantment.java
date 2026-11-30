package com.pvpranked.enchantments;

import com.pvpranked.item.MaceItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.Enchantment.Rarity;

public abstract class MaceEnchantment extends Enchantment {
   protected MaceEnchantment(Rarity weight, EnchantmentCategory target, EquipmentSlot[] slotTypes) {
      super(weight, target, slotTypes);
   }

   public boolean canEnchant(ItemStack stack) {
      return stack.getItem() instanceof MaceItem;
   }

   public boolean isTradeable() {
      return false;
   }

   public boolean isDiscoverable() {
      return false;
   }
}
