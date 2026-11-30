package com.pvpranked.enchantments;

import net.minecraft.world.item.enchantment.Enchantment;

public class BreachEnchantment extends MaceEnchantment {
    @Override
    public int getMaxLevel() {
        return 4;
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        return !(other instanceof DensityEnchantment) && super.checkCompatibility(other);
    }
}
