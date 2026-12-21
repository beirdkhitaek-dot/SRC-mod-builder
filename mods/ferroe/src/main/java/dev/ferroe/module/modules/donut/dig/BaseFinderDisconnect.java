package dev.ferroe.module.modules.donut.dig;

import dev.ferroe.FerroeClient;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

public final class BaseFinderDisconnect {
   private BaseFinderDisconnect() {
   }

   public static void foundBase(Minecraft mc, String moduleName, int storageSlots, double x, double y, double z) {
      String msg = String.format("[%s] Base found — %d storage slots @ %.0f %.0f %.0f",
            moduleName, storageSlots, x, y, z);
      FerroeClient.notifications().pushModuleAlert(moduleName + " · base found");
      disconnect(mc, msg);
   }

   public static void disconnect(Minecraft mc, String reason) {
      ClientPacketListener conn = mc != null ? mc.getConnection() : null;
      if (conn != null) {
         conn.getConnection().disconnect(Component.literal(reason));
      }
   }
}
