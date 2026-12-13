package com.petey.paid;

import com.petey.addon.gui.PeteyPanels;
import com.petey.addon.hook.PaidHooks;
import com.petey.addon.modules.HiddenEspModule;
import com.petey.addon.modules.OreSimMinerModule;
import com.petey.addon.modules.SpawnerExtractorModule;
import com.petey.addon.modules.StaffAlertsModule;
import com.petey.addon.modules.TunnelFlyModule;
import com.petey.addon.staff.StaffToastHud;
import com.petey.core.addon.CoreAddon;
import com.petey.core.module.ClientModule;
import com.petey.core.module.ModuleRegistry;
import com.petey.paid.dashboard.DashboardController;
import com.petey.paid.mobile.MobileSupport;

public final class PeteyPaid extends CoreAddon {
   public void onInitialize() {
      MobileSupport.init();
      TunnelFlyModule var1 = new TunnelFlyModule();
      StaffAlertsModule var2 = new StaffAlertsModule();
      HiddenEspModule var3 = new HiddenEspModule();
      SpawnerExtractorModule var4 = new SpawnerExtractorModule();
      OreSimMinerModule var5 = new OreSimMinerModule();
      ModuleRegistry.add(var1);
      ModuleRegistry.add(var2);
      ModuleRegistry.add(var3);
      ModuleRegistry.add(var4);
      ModuleRegistry.add(var5);
      PeteyPanels.plus(new ClientModule[]{var1, var2, var3, var4, var5});
      StaffToastHud.register();
      PaidHooks.tunnelFly = new TunnelFlyHookImpl();
      try {
         DashboardController.init();
      } catch (Throwable var6) {
         System.err.println("[Petey+] The TunnelFly dashboard could not start, carrying on without it: " + var6);
      }
   }

   public String getPackage() {
      return "com.petey.paid";
   }
}
