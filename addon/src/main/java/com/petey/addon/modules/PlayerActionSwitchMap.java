package com.petey.addon.modules;

import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;

// $VF: synthetic class
class PlayerActionSwitchMap {
   static final int[] ACTION_ORDINAL_MAP = new int[((Action[])Action.values()).length];

   static {
      try {
         ACTION_ORDINAL_MAP[Action.START_DESTROY_BLOCK.ordinal()] = 1;
      } catch (NoSuchFieldError var3) {
      }

      try {
         ACTION_ORDINAL_MAP[Action.STOP_DESTROY_BLOCK.ordinal()] = 2;
      } catch (NoSuchFieldError var2) {
      }

      try {
         ACTION_ORDINAL_MAP[Action.ABORT_DESTROY_BLOCK.ordinal()] = 3;
      } catch (NoSuchFieldError var1) {
      }
   }
}
