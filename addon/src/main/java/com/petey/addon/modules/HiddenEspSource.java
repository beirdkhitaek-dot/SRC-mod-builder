package com.petey.addon.modules;

enum HiddenEspSource {
   BLOCK_SOUND,
   BLOCK_EVENT,
   WORLD_EVENT,
   BLOCK_UPDATE,
   MINING,
   MOB_SOUND,
   ENTITY;

   private static final HiddenEspSource[] $VALUES = $values();

   private static HiddenEspSource[] $values() {
      return new HiddenEspSource[]{BLOCK_SOUND, BLOCK_EVENT, WORLD_EVENT, BLOCK_UPDATE, MINING, MOB_SOUND, ENTITY};
   }
}
