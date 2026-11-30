package com.pvpranked.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.ModifyEntries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;

public class ModItems {
   public static final Item MACE = register(new MaceItem(new Properties().rarity(Rarity.EPIC).durability(500)), "mace");
   public static final Item WIND_CHARGE = register(new WindChargeItem(new Properties()), "wind_charge");

   public static Item register(Item item, String id) {
      ResourceLocation itemID = new ResourceLocation("faithfulmace", id);
      return (Item)Registry.register(BuiltInRegistries.ITEM, itemID, item);
   }

   public static void initialize() {
      ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register((ModifyEntries)itemGroup -> itemGroup.method_45421(MACE));
      ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register((ModifyEntries)itemGroup -> itemGroup.method_45421(WIND_CHARGE));
   }
}
