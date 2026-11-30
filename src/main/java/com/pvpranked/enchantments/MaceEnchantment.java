package com.pvpranked.enchantments;

import com.pvpranked.item.MaceItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

public abstract class MaceEnchantment extends Enchantment {
    private static final EnchantmentCategory MACE = EnchantmentCategory.create("FAITHFULMACE_MACE", item -> item instanceof MaceItem);

    protected MaceEnchantment() {
        super(Rarity.RARE, MACE, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        return stack.getItem() instanceof MaceItem;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }

    @Override
    public boolean isDiscoverable() {
        return false;
    }

    @Override
    public int getMinCost(int level) {
        return 1;
    }
}
