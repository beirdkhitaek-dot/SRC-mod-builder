package com.petey.addon.modules;

import com.petey.core.module.impl.misc.FreecamModule;
import java.lang.reflect.Field;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.World;

public final class DroneCameraController {
   private static boolean enabled;
   private static boolean cullingActive = true;
   private static boolean savedChunkCulling = true;
   private static Boolean savedEntityCulling;
   private static Perspective savedPerspective;
   private static float targetYaw;
   private static float maxDistance = 8.0F;
   private static long manualLookUntilNanos;
   private static long lastUpdateNanos;
   private static boolean initialized;
   private static double anchorX;
   private static double anchorY;
   private static double anchorZ;
   private static double currentDistance;
   public static double cameraX;
   public static double cameraY;
   public static double cameraZ;
   public static float cameraYaw;
   public static float cameraPitch = 25.0F;

   private DroneCameraController() {
   }

   static void updateState(boolean var0, float var1, float var2) {
      MinecraftClient var3 = MinecraftClient.getInstance();
      if (var0 && var3.player != null && var3.world != null) {
         targetYaw = var1;
         maxDistance = MathHelper.clamp(var2, 3.0F, 30.0F);
         if (!enabled) {
            enabled = true;
            savedPerspective = var3.options.getPerspective();
            if (savedPerspective.isFirstPerson()) {
               var3.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }

            initialized = false;
            cameraYaw = var1;
            cameraPitch = 25.0F;
            manualLookUntilNanos = 0L;
         }

         setCullingEnabled(var3, (!isActive()));
      } else if (enabled) {
         enabled = false;
         setCullingEnabled(var3, true);
         if (savedPerspective != null && var3.options != null) {
            var3.options.setPerspective(savedPerspective);
         }

         savedPerspective = null;
      }
   }

   private static void setCullingEnabled(MinecraftClient var0, boolean var1) {
      if (var1 != cullingActive) {
         cullingActive = var1;
         if (!var1) {
            savedChunkCulling = var0.chunkCullingEnabled;
            var0.chunkCullingEnabled = false;
            savedEntityCulling = getOrSetEntityCulling(null);
            getOrSetEntityCulling(Boolean.FALSE);
         } else {
            var0.chunkCullingEnabled = savedChunkCulling;
            if (savedEntityCulling != null) {
               getOrSetEntityCulling(savedEntityCulling);
            }

            savedEntityCulling = null;
         }

         if (var0.worldRenderer != null) {
            var0.worldRenderer.scheduleTerrainUpdate();
         }
      }
   }

   private static Boolean getOrSetEntityCulling(Boolean var0) {
      try {
         Field var1 = Class.forName("dev.tr7zw.entityculling.versionless.EntityCullingVersionlessBase").getField("enabled");
         boolean var2 = var1.getBoolean(null);
         if (var0 != null) {
            var1.setBoolean(null, var0);
         }

         return var2;
      } catch (Throwable var3) {
         return null;
      }
   }

   public static boolean isActive() {
      MinecraftClient var0 = MinecraftClient.getInstance();
      return (enabled && var0.player != null && !var0.options.getPerspective().isFirstPerson() && FreecamModule.active == null);
   }

   public static boolean onMouseLook(double var0, double var2) {
      if (!isActive()) {
         return false;
      } else if (var0 == 0.0 && var2 == 0.0) {
         return true;
      } else {
         cameraYaw += (float)var0 * 0.15F;
         cameraPitch = MathHelper.clamp(cameraPitch + (float)var2 * 0.15F, -89.0F, 89.0F);
         manualLookUntilNanos = System.nanoTime() + 5000000000L;
         return true;
      }
   }

   public static boolean updateCamera(World var0, Entity var1, float var2) {
      MinecraftClient var3 = MinecraftClient.getInstance();
      if (isActive() && var1 == var3.player && var0 != null) {
         long var4 = System.nanoTime();
         double var6 = MathHelper.clamp((var4 - lastUpdateNanos) / 1.0E9, 0.0, 0.1);
         lastUpdateNanos = var4;
         double var8 = MathHelper.lerp(var2, var1.lastX, var1.getX());
         double var10 = MathHelper.lerp(var2, var1.lastY, var1.getY()) + 1.0;
         double var12 = MathHelper.lerp(var2, var1.lastZ, var1.getZ());
         double var14 = (var8 - anchorX) * (var8 - anchorX) + (var10 - anchorY) * (var10 - anchorY) + (var12 - anchorZ) * (var12 - anchorZ);
         if (initialized && !(var14 > 144.0)) {
            double var16 = 1.0 - Math.exp(-var6 * 14.0);
            double var18 = 1.0 - Math.exp(-var6 * 4.0);
            anchorX = anchorX + (var8 - anchorX) * var16;
            anchorZ = anchorZ + (var12 - anchorZ) * var16;
            anchorY = anchorY + (var10 - anchorY) * var18;
         } else {
            initialized = true;
            anchorX = var8;
            anchorY = var10;
            anchorZ = var12;
            currentDistance = 1.5;
         }

         if (var4 > manualLookUntilNanos) {
            float var31 = (float)(1.0 - Math.exp(-var6 * 2.5));
            cameraYaw = cameraYaw + MathHelper.wrapDegrees(targetYaw - cameraYaw) * var31;
            cameraPitch = cameraPitch + (25.0F - cameraPitch) * var31;
         }

         float var32 = cameraYaw * (float) (Math.PI / 180.0);
         float var17 = cameraPitch * (float) (Math.PI / 180.0);
         double var33 = -MathHelper.sin(var32) * MathHelper.cos(var17);
         double var20 = -MathHelper.sin(var17);
         double var22 = MathHelper.cos(var32) * MathHelper.cos(var17);
         double var24 = maxDistance;
         byte var26 = 0;
         Mutable var27 = new Mutable();

         for (double var28 = 0.5; var28 <= maxDistance; var28 += 0.25) {
            var27.set(MathHelper.floor(anchorX - var33 * var28), MathHelper.floor(anchorY - var20 * var28), MathHelper.floor(anchorZ - var22 * var28));
            BlockState var30 = var0.getBlockState(var27);
            if (!var30.getFluidState().isEmpty()) {
               var24 = var28 - 0.5;
               break;
            }

            if (var30.isOpaqueFullCube()) {
               var26 = 1;
            } else if (var26 != 0) {
               var24 = var28 - 0.4;
               break;
            }
         }

         var24 = Math.max(1.5, var24);
         currentDistance = var24 < currentDistance ? var24 : currentDistance + (var24 - currentDistance) * (1.0 - Math.exp(-var6 * 4.0));
         cameraX = anchorX - var33 * currentDistance;
         cameraY = anchorY - var20 * currentDistance;
         cameraZ = anchorZ - var22 * currentDistance;
         return true;
      } else {
         return false;
      }
   }

   private static final float DEFAULT_PITCH = 25.0F;
   private static final float MIN_DISTANCE = 1.5F;
}
