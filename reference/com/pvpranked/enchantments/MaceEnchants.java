package com.pvpranked.enchantments;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

public class MaceEnchants {
   public static Enchantment DENSITY = new DensityEnchantment();
   public static Enchantment BREACH = new BreachEnchantment();
   public static Enchantment WIND_BURST = new WindBurstEnchantment();

   public static void initialize() {
      Registry.register(BuiltInRegistries.ENCHANTMENT, new ResourceLocation("faithfulmace", "density"), DENSITY);
      Registry.register(BuiltInRegistries.ENCHANTMENT, new ResourceLocation("faithfulmace", "breach"), BREACH);
      Registry.register(BuiltInRegistries.ENCHANTMENT, new ResourceLocation("faithfulmace", "wind_burst"), WIND_BURST);
   }
}
