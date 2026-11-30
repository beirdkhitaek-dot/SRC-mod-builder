package com.pvpranked.enchantments;

import net.minecraft.world.item.enchantment.Enchantment;

public class DensityEnchantment extends MaceEnchantment {
    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    protected boolean checkCompatibility(Enchantment other) {
        return !(other instanceof BreachEnchantment) && super.checkCompatibility(other);
    }
}
