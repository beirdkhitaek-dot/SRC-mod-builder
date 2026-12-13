package com.petey.paid.dashboard;

import com.google.gson.JsonElement;

interface LocalDashboardBridge {
   String getStateJson(long var1);

   String getSettingsJson(long var1);

   String handleControl(String var1, long var2);

   String handleSetSetting(String var1, JsonElement var2, long var3);
}
