package com.petey.paid.rec;

import net.minecraft.network.NetworkPhase;

// $VF: synthetic class
class NetworkPhaseSwitchMap {
   static final int[] NETWORK_PHASE_ORDINAL_MAP = new int[((NetworkPhase[])NetworkPhase.values()).length];

   static {
      try {
         NETWORK_PHASE_ORDINAL_MAP[NetworkPhase.HANDSHAKING.ordinal()] = 1;
      } catch (NoSuchFieldError var5) {
      }

      try {
         NETWORK_PHASE_ORDINAL_MAP[NetworkPhase.STATUS.ordinal()] = 2;
      } catch (NoSuchFieldError var4) {
      }

      try {
         NETWORK_PHASE_ORDINAL_MAP[NetworkPhase.LOGIN.ordinal()] = 3;
      } catch (NoSuchFieldError var3) {
      }

      try {
         NETWORK_PHASE_ORDINAL_MAP[NetworkPhase.CONFIGURATION.ordinal()] = 4;
      } catch (NoSuchFieldError var2) {
      }

      try {
         NETWORK_PHASE_ORDINAL_MAP[NetworkPhase.PLAY.ordinal()] = 5;
      } catch (NoSuchFieldError var1) {
      }
   }
}
