package com.petey.addon.modules;

enum PlacementModifierType {
   COUNT,
   RARITY,
   SQUARE,
   HEIGHT,
   BIOME;

   private static final PlacementModifierType[] $VALUES = $values();

   private static PlacementModifierType[] $values() {
      return new PlacementModifierType[]{COUNT, RARITY, SQUARE, HEIGHT, BIOME};
   }
}
