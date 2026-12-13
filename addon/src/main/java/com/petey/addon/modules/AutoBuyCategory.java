package com.petey.addon.modules;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

enum AutoBuyCategory {
   TOTEM(Items.TOTEM_OF_UNDYING, "ah totem", 5, 15, false, "totems"),
   FOOD(Items.GOLDEN_CARROT, "ah golden carrot stack", 15, 16, true, "golden carrots"),
   ROCKET(Items.FIREWORK_ROCKET, "ah rocket stack", 15, 16, true, "rockets"),
   PEARL(Items.ENDER_PEARL, "ah pearl stack", 3, 4, true, "ender pearls"),
   XP(Items.EXPERIENCE_BOTTLE, "ah xp stack", 15, 16, true, "XP bottles");

   final Item item;
   final String ahCommand;
   final String displayName;
   final int buyBelowCount;
   final int targetCount;
   final boolean requireFullStack;
   private static final AutoBuyCategory[] $VALUES = $values();

   private AutoBuyCategory(Item var3, String var4, int var5, int var6, boolean var7, String var8) {
      this.item = var3;
      this.ahCommand = var4;
      this.buyBelowCount = var5;
      this.targetCount = var6;
      this.requireFullStack = var7;
      this.displayName = var8;
   }

   private static AutoBuyCategory[] $values() {
      return new AutoBuyCategory[]{TOTEM, FOOD, ROCKET, PEARL, XP};
   }
}
