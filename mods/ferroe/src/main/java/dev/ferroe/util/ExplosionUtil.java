package dev.ferroe.util;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Conservative explosion damage estimates for placement safety gates. */
public final class ExplosionUtil {
   private ExplosionUtil() {
   }

   public static float predictDamage(LivingEntity victim, Vec3 centre, double radius) {
      if (victim == null || centre == null) {
         return 0.0F;
      }
      Vec3 sample = new Vec3(
            victim.getX(),
            victim.getY() + victim.getEyeHeight() * 0.5,
            victim.getZ());
      double distance = sample.distanceTo(centre);
      if (distance > radius * 2.0) {
         return 0.0F;
      }
      double impact = 1.0 - distance / (radius * 2.0);
      double base = ((impact * impact + impact) * 0.5) * 8.0 * radius + 1.0;
      if (base <= 0.0) {
         return 0.0F;
      }
      return (float) (base * 0.5);
   }

   public static Vec3 crystalCentre(int bx, int by, int bz) {
      return new Vec3(bx + 0.5, by + 1.0, bz + 0.5);
   }

   public static Vec3 anchorCentre(int bx, int by, int bz) {
      return new Vec3(bx + 0.5, by + 0.5, bz + 0.5);
   }

   public static boolean anchorDetonateSafe(int bx, int by, int bz, float maxSelfDamage) {
      var player = net.minecraft.client.Minecraft.getInstance().player;
      if (player == null) {
         return false;
      }
      float dmg = predictDamage(player, anchorCentre(bx, by, bz), 5.0);
      return dmg <= maxSelfDamage;
   }
}
