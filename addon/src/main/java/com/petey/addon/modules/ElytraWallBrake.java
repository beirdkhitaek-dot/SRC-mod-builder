package com.petey.addon.modules;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShapes;

public final class ElytraWallBrake {
   public static boolean enabled;
   public static int pausedTicks;
   public static int stopCount;
   private static boolean cancelGlide;
   private static boolean zeroVelocity;
   private static int brakeTicks;

   private ElytraWallBrake() {
   }

   public static void tick(ClientPlayerEntity var0) {
      zeroVelocity = false;
      cancelGlide = false;
      if (!enabled) {
         brakeTicks = 0;
      } else if (var0.isGliding() && !var0.isOnGround() && !var0.isTouchingWater() && !var0.isInLava() && !var0.isClimbing() && !var0.hasVehicle()) {
         double var1 = var0.getVelocity().horizontalLength();
         if (!(var1 <= 0.25) || brakeTicks != 0) {
            Vec3d var3 = simulateGlideVelocity(var0.getVelocity(), var0.getYaw(), var0.getPitch());
            if (!checkWallCollision(var0, var3, 2.2)) {
               brakeTicks = 0;
            } else {
               int var4 = !var0.getEntityWorld()
                     .getEntitiesByClass(FireworkRocketEntity.class, var0.getBoundingBox().expand(4.0), ElytraWallBrake::isActiveRocket)
                     .isEmpty()
                  ? 1
                  : 0;
               if (brakeTicks >= 6 && (var4 == 0 || brakeTicks >= 18)) {
                  zeroVelocity = true;
                  brakeTicks = 0;
                  stopCount++;
               } else {
                  cancelGlide = true;
                  brakeTicks++;
                  pausedTicks++;
               }
            }
         }
      } else {
         brakeTicks = 0;
      }
   }

   public static boolean willHitWall(ClientPlayerEntity var0, double var1) {
      if (var0.isGliding() && !var0.isOnGround() && !var0.isTouchingWater() && !var0.isInLava()) {
         return (boolean)(var0.getVelocity().horizontalLength() <= 0.25
            ? 0
            : checkWallCollision(var0, simulateGlideVelocity(var0.getVelocity(), var0.getYaw(), var0.getPitch()), var1));
      } else {
         return false;
      }
   }

   public static boolean shouldCancelGlide() {
      return cancelGlide;
   }

   public static boolean shouldZeroVelocity() {
      return zeroVelocity;
   }

   private static boolean checkWallCollision(ClientPlayerEntity var0, Vec3d var1, double var2) {
      int var4 = Math.abs(var1.x) >= Math.abs(var1.z) ? 1 : 0;
      Box var5 = var0.getBoundingBox().expand(var4 != 0 ? 0.0 : -0.1, -0.05, var4 != 0 ? -0.1 : 0.0);
      if (var4 != 0) {
         double var8 = var1.x * var2 + Math.signum(var1.x) * 0.3;
         return (var8 != 0.0
               && isBlocked(
                  VoxelShapes.calculateMaxOffset(Axis.X, var5, var0.getEntityWorld().getBlockCollisions(var0, var5.stretch(var8, 0.0, 0.0)), var8), var8
               ));
      } else {
         double var6 = var1.z * var2 + Math.signum(var1.z) * 0.3;
         return (var6 != 0.0
               && isBlocked(
                  VoxelShapes.calculateMaxOffset(Axis.Z, var5, var0.getEntityWorld().getBlockCollisions(var0, var5.stretch(0.0, 0.0, var6)), var6), var6
               ));
      }
   }

   private static boolean isBlocked(double var0, double var2) {
      return (Math.abs(var0) < Math.abs(var2) - 1.0E-7);
   }

   private static Vec3d simulateGlideVelocity(Vec3d var0, float var1, float var2) {
      float var3 = var2 * (float) (Math.PI / 180.0);
      float var4 = -var1 * (float) (Math.PI / 180.0);
      double var5 = MathHelper.sin(var4) * MathHelper.cos(var3);
      double var7 = MathHelper.cos(var4) * MathHelper.cos(var3);
      double var9 = Math.sqrt(var5 * var5 + var7 * var7);
      double var11 = var0.horizontalLength();
      double var13 = MathHelper.square(Math.cos(var3));
      var0 = var0.add(0.0, 0.08 * (-1.0 + var13 * 0.75), 0.0);
      if (var0.y < 0.0 && var9 > 0.0) {
         double var15 = var0.y * -0.1 * var13;
         var0 = var0.add(var5 * var15 / var9, var15, var7 * var15 / var9);
      }

      if (var3 < 0.0F && var9 > 0.0) {
         double var18 = var11 * -MathHelper.sin(var3) * 0.04;
         var0 = var0.add(-var5 * var18 / var9, var18 * 3.2, -var7 * var18 / var9);
      }

      if (var9 > 0.0) {
         var0 = var0.add((var5 / var9 * var11 - var0.x) * 0.1, 0.0, (var7 / var9 * var11 - var0.z) * 0.1);
      }

      return var0.multiply(0.99F, 0.98F, 0.99F);
   }

   private static boolean isActiveRocket(FireworkRocketEntity var0) {
      return (!var0.isRemoved());
   }

   private static final double MIN_HORIZONTAL_SPEED = 0.25;
   private static final double LOOKAHEAD_TICKS = 2.2;
   private static final double COLLISION_MARGIN = 0.3;
}
