package com.pvpranked.mixin;

import com.pvpranked.EnchantmentSmashDamageInterface;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({Enchantment.class})
public abstract class EnchantmentSmashDamageInterfaceMixin implements EnchantmentSmashDamageInterface {
}
