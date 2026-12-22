package dev.ferroe.module.modules.donut.dig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/**
 * Leave the current multiplayer server and auto-rejoin the same address.
 * Caller keeps the module enabled and resumes work after the world loads again.
 */
public final class BaseFinderReconnect {
   private ServerData target;
   private int waitTicks;
   private boolean disconnectIssued;
   private boolean connectIssued;

   public void begin(Minecraft mc, String reason) {
      ServerData current = mc != null ? mc.getCurrentServer() : null;
      if (current == null || current.ip == null || current.ip.isBlank()) {
         target = null;
         return;
      }
      target = new ServerData(current.name != null ? current.name : current.ip, current.ip, current.type());
      try {
         target.copyFrom(current);
      } catch (Throwable ignored) {
      }
      waitTicks = 25;
      disconnectIssued = false;
      connectIssued = false;
      disconnectNow(mc, reason != null ? reason : "Rejoining…");
      disconnectIssued = true;
   }

   public boolean active() {
      return target != null;
   }

   public void cancel() {
      target = null;
      waitTicks = 0;
      disconnectIssued = false;
      connectIssued = false;
   }

   /**
    * @return {@code true} when back in a playable world and ready to resume.
    */
   public boolean tick(Minecraft mc) {
      if (target == null || mc == null) {
         return false;
      }

      if (mc.player != null && mc.level != null && mc.getConnection() != null
            && !(mc.screen instanceof ConnectScreen)) {
         // Fully back in-game on the rejoined server.
         cancel();
         return true;
      }

      if (waitTicks > 0) {
         --waitTicks;
         return false;
      }

      if (mc.getConnection() != null && !connectIssued) {
         disconnectNow(mc, "Rejoining…");
         waitTicks = 30;
         return false;
      }

      if (!connectIssued) {
         try {
            ServerAddress address = ServerAddress.parseString(target.ip);
            ConnectScreen.startConnecting(new TitleScreen(), mc, address, target, false, null);
            connectIssued = true;
            waitTicks = 80;
         } catch (Throwable t) {
            waitTicks = 60;
         }
      }
      return false;
   }

   private static void disconnectNow(Minecraft mc, String reason) {
      try {
         if (mc != null && mc.getConnection() != null) {
            mc.getConnection().getConnection().disconnect(Component.literal(reason));
         }
      } catch (Throwable ignored) {
      }
   }
}
