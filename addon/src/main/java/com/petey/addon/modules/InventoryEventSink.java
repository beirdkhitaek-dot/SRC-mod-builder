package com.petey.addon.modules;

interface InventoryEventSink {
   void logEvent(String var1, String var2, long var3);

   void notifyUser(String var1, boolean var2, long var3);
}
