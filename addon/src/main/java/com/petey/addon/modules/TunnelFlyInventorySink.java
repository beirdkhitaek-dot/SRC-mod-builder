package com.petey.addon.modules;

class TunnelFlyInventorySink implements InventoryEventSink {
   final TunnelFlyModule module;

   TunnelFlyInventorySink(TunnelFlyModule var1) {
      this.module = var1;
   }

   @Override
   public void logEvent(String var1, String var2, long var3) {
   }

   @Override
   public void notifyUser(String var1, boolean var2, long var3) {
   }
}
