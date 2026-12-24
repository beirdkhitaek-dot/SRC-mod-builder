package com.petey.paid.dashboard;

import com.google.gson.JsonElement;
import com.petey.addon.modules.TunnelFlyModule;
import com.petey.core.module.ModuleRegistry;
import net.minecraft.client.MinecraftClient;

class DashboardCallback implements LocalDashboardBridge {
   @Override
   public String getStateJson(long var1) {
      return DashboardController.runOnClientThread(
         () -> DashboardController.buildStateJson(MinecraftClient.getInstance(), (TunnelFlyModule)ModuleRegistry.get(TunnelFlyModule.class))
      );
   }

   @Override
   public String getSettingsJson(long var1) {
      return DashboardController.runOnClientThread(DashboardController::buildSettingsJson);
   }

   @Override
   public String handleControl(String var1, long var2) {
      return DashboardController.runOnClientThread(() -> DashboardController.executeControlAction(var1));
   }

   @Override
   public String handleSetSetting(String var1, JsonElement var2, long var3) {
      return DashboardController.runOnClientThread(() -> DashboardController.applySettingValue(var1, var2));
   }
}
