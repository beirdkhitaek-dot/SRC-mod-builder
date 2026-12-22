package dev.ferroe.module.modules.render;

import net.minecraft.world.entity.LivingEntity;

/** Soft lock for Target HUD after attacking. */
public final class TargetLock {
   private static LivingEntity entity;
   private static long untilNs;

   private TargetLock() {
   }

   public static void lock(LivingEntity living, double lingerSeconds) {
      if (living == null || !living.isAlive()) {
         return;
      }
      entity = living;
      untilNs = System.nanoTime() + (long) (lingerSeconds * 1_000_000_000L);
   }

   public static LivingEntity get(double lingerSeconds) {
      long now = System.nanoTime();
      if (entity == null || !entity.isAlive() || now > untilNs) {
         entity = null;
         return null;
      }
      // Refresh window while still valid so attack linger matches module setting.
      untilNs = Math.max(untilNs, now + (long) (lingerSeconds * 0.25 * 1_000_000_000L));
      return entity;
   }

   public static void clear() {
      entity = null;
      untilNs = 0L;
   }
}
