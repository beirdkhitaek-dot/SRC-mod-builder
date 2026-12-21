package dev.ferroe.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CombatHelper {
   private CombatHelper() {
   }

   public static boolean isValidTarget(LivingEntity entity, boolean includeMobs) {
      if (entity == null || !entity.isAlive() || entity.isRemoved()) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && entity == mc.player) {
         return false;
      }
      if (entity instanceof Player) {
         return true;
      }
      return includeMobs && entity instanceof Mob;
   }

   public static LivingEntity closestEnemy(double range, boolean includeMobs) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return null;
      }
      LivingEntity best = null;
      double bestSq = range * range;
      AABB box = mc.player.getBoundingBox().inflate(range);
      for (Entity e : mc.level.getEntities(mc.player, box)) {
         if (!(e instanceof LivingEntity living)) {
            continue;
         }
         if (!isValidTarget(living, includeMobs)) {
            continue;
         }
         double d2 = mc.player.distanceToSqr(living);
         if (d2 <= bestSq) {
            bestSq = d2;
            best = living;
         }
      }
      return best;
   }

   public static boolean canPlaceCrystalAt(BlockPos base) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || base == null) {
         return false;
      }
      if (!mc.level.getBlockState(base.above()).isAir()) {
         return false;
      }
      if (!mc.level.getBlockState(base.above(2)).isAir()) {
         return false;
      }
      AABB spawn = new AABB(base.above());
      return mc.level.getEntitiesOfClass(EndCrystal.class, spawn, c -> true).isEmpty();
   }

   public static EndCrystal nearestCrystal(double range) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return null;
      }
      double rSq = range * range;
      EndCrystal best = null;
      double bestSq = Double.MAX_VALUE;
      AABB box = mc.player.getBoundingBox().inflate(range);
      for (EndCrystal crystal : mc.level.getEntitiesOfClass(EndCrystal.class, box, c -> true)) {
         double sq = mc.player.distanceToSqr(crystal);
         if (sq > rSq) {
            continue;
         }
         if (sq < bestSq) {
            bestSq = sq;
            best = crystal;
         }
      }
      return best;
   }

   public static BlockPos nearestChargedAnchor(double range) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return null;
      }
      BlockPos origin = mc.player.blockPosition();
      int r = Math.max(1, (int) Math.ceil(range));
      double rSq = range * range;
      BlockPos best = null;
      double bestSq = Double.MAX_VALUE;
      for (int dx = -r; dx <= r; dx++) {
         for (int dy = -r; dy <= r; dy++) {
            for (int dz = -r; dz <= r; dz++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               double sq = mc.player.distanceToSqr(Vec3.atCenterOf(pos));
               if (sq > rSq) {
                  continue;
               }
               BlockState st = mc.level.getBlockState(pos);
               if (!st.is(Blocks.RESPAWN_ANCHOR)) {
                  continue;
               }
               if (!BlockHelper.isAnchorCharged(pos)) {
                  continue;
               }
               if (sq < bestSq) {
                  bestSq = sq;
                  best = pos.immutable();
               }
            }
         }
      }
      return best;
   }

   public static BlockPos bestCrystalBase(LivingEntity focus, double maxRange,
         float maxSelfDamage, float minTargetDamage, boolean includeMobs) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || focus == null) {
         return null;
      }
      BlockPos near = focus.blockPosition();
      BlockPos best = null;
      double bestPlaceSq = Double.MAX_VALUE;
      double r = maxRange;
      for (int dx = -2; dx <= 2; dx++) {
         for (int dy = -1; dy <= 2; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
               BlockPos pos = near.offset(dx, dy, dz);
               BlockState state = mc.level.getBlockState(pos);
               if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK)) {
                  continue;
               }
               if (!canPlaceCrystalAt(pos)) {
                  continue;
               }
               double sq = mc.player.distanceToSqr(Vec3.atCenterOf(pos));
               if (sq > r * r) {
                  continue;
               }
               Vec3 centre = ExplosionUtil.crystalCentre(pos.getX(), pos.getY(), pos.getZ());
               float selfDmg = ExplosionUtil.predictDamage(mc.player, centre, 6.0);
               if (selfDmg > maxSelfDamage) {
                  continue;
               }
               float targetDmg = ExplosionUtil.predictDamage(focus, centre, 6.0);
               if (targetDmg < minTargetDamage) {
                  continue;
               }
               if (sq < bestPlaceSq) {
                  bestPlaceSq = sq;
                  best = pos.immutable();
               }
            }
         }
      }
      return best;
   }

   public static BlockPos bestCrystalBaseForNearestEnemy(double searchRange, double placeRange,
         float maxSelfDamage, float minTargetDamage, boolean includeMobs) {
      LivingEntity focus = closestEnemy(searchRange, includeMobs);
      if (focus == null) {
         return null;
      }
      return bestCrystalBase(focus, placeRange, maxSelfDamage, minTargetDamage, includeMobs);
   }
}
