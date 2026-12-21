package dev.ferroe.module.modules.donut.dig;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Locked horizontal heading from a yaw (supports diagonals). */
public record TunnelHeading(float yaw, double forwardX, double forwardZ, double leftX, double leftZ) {
   public static TunnelHeading fromYaw(float yaw) {
      float norm = Mth.wrapDegrees(yaw);
      double rad = Math.toRadians(norm);
      double fx = -Math.sin(rad);
      double fz = Math.cos(rad);
      double len = Math.hypot(fx, fz);
      if (len > 1.0E-6) {
         fx /= len;
         fz /= len;
      } else {
         fx = 0.0;
         fz = 1.0;
      }
      return new TunnelHeading(norm, fx, fz, -fz, fx);
   }

   /** Snap player look yaw to the nearest 8-way heading (N, NE, E, …). */
   public static TunnelHeading fromLookYaw(float yaw) {
      float norm = Mth.wrapDegrees(yaw);
      float snapped = (float) (Math.round(norm / 45.0) * 45.0);
      return fromYaw(snapped);
   }

   /** Block one step ahead on the locked 8-way axis. */
   public BlockPos forwardBlock(BlockPos feet) {
      int sx = (int) Math.round(forwardX);
      int sz = (int) Math.round(forwardZ);
      if (sx == 0 && sz == 0) {
         sz = 1;
      }
      return feet.offset(sx, 0, sz);
   }
}
