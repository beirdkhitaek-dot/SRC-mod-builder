package com.petey.addon.modules;

enum TunnelFlyState {
   DESCEND,
   TUNNEL,
   ACQUIRE,
   FLY,
   LEAVING;

   private static final TunnelFlyState[] $VALUES = $values();

   private static TunnelFlyState[] $values() {
      return new TunnelFlyState[]{DESCEND, TUNNEL, ACQUIRE, FLY, LEAVING};
   }
}
