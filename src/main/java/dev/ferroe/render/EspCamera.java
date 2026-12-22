package dev.ferroe.render;

import dev.ferroe.module.modules.misc.FreecamModule;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** World origin used for ESP scans and range checks (camera while in freecam). */
public final class EspCamera {
   private EspCamera() {
   }

   public static Vec3 origin(Minecraft mc) {
      if (mc == null) {
         return Vec3.ZERO;
      }
      FreecamModule freecam = FreecamModule.get();
      if (freecam != null && freecam.isActive()) {
         float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
         return freecam.getInterpolatedPos(pt);
      }
      Player player = mc.player;
      return player != null ? player.position() : Vec3.ZERO;
   }

   public static BlockPos blockPos(Minecraft mc) {
      return BlockPos.containing(origin(mc));
   }

   public static double distanceSq(Minecraft mc, double x, double y, double z) {
      Vec3 o = origin(mc);
      double dx = x - o.x;
      double dy = y - o.y;
      double dz = z - o.z;
      return dx * dx + dy * dy + dz * dz;
   }
}
