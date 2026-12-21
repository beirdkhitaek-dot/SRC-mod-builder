package dev.ferroe.render;

import dev.ferroe.module.modules.render.HoleEspModule;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Vector3fc;

/**
 * Marks player-drilled vertical shafts — 1x1 and 3x1 footprints going downward
 * (Donut SMP amethyst drill holes).
 */
public final class HoleEspRenderer {
   private static final int SCAN_INTERVAL_TICKS = 5;
   private static final int RADIUS = 24;
   private static final int SCAN_ABOVE = 8;
   private static final int SCAN_BELOW = 48;

   private static volatile List<Hole> cache = List.of();
   private static int tickCounter;

   private HoleEspRenderer() {
   }

   public static void clear() {
      cache = List.of();
      tickCounter = 0;
   }

   public static void forceScan(HoleEspModule module) {
      tickCounter = 0;
      scan(module);
   }

   public static void scan(HoleEspModule module) {
      if (tickCounter++ % SCAN_INTERVAL_TICKS != 0) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      LocalPlayer player = mc.player;
      if (level == null || player == null) {
         return;
      }
      int minDepth = module.minDepth.getInt();
      BlockPos origin = player.blockPosition();
      BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
      List<Hole> found = new ArrayList<>();
      Set<Long> seen = new HashSet<>();
      int minY = level.getMinY();
      int topY = origin.getY() + SCAN_ABOVE;
      int bottomY = origin.getY() - SCAN_BELOW;

      for (int dx = -RADIUS; dx <= RADIUS; ++dx) {
         for (int dz = -RADIUS; dz <= RADIUS; ++dz) {
            int baseX = origin.getX() + dx;
            int baseZ = origin.getZ() + dz;
            for (int y = topY; y >= bottomY; --y) {
               int skipDown = 0;
               if (module.wants1x1()) {
                  skipDown = Math.max(skipDown, tryAddShaft(level, cursor, seen, found, baseX, y, baseZ, 1, 1,
                        minDepth, minY, HoleKind.SHAFT_1X1));
               }
               if (module.wants3x1()) {
                  skipDown = Math.max(skipDown, tryAddShaft(level, cursor, seen, found, baseX, y, baseZ, 3, 1,
                        minDepth, minY, HoleKind.SHAFT_3X1));
                  skipDown = Math.max(skipDown, tryAddShaft(level, cursor, seen, found, baseX, y, baseZ, 1, 3,
                        minDepth, minY, HoleKind.SHAFT_3X1));
               }
               if (skipDown > 1) {
                  y -= skipDown - 1;
               }
            }
         }
      }
      cache = found;
   }

   /** @return shaft depth when added, otherwise 0 */
   private static int tryAddShaft(ClientLevel level, BlockPos.MutableBlockPos cursor, Set<Long> seen,
                                   List<Hole> found, int x, int startY, int z,
                                   int sizeX, int sizeZ, int minDepth, int minY, HoleKind kind) {
      if (!isFootprintAir(level, cursor, x, startY, z, sizeX, sizeZ)) {
         return 0;
      }
      if (!hasSolidCeiling(level, cursor, x, startY, z, sizeX, sizeZ)) {
         return 0;
      }
      int depth = measureShaftDepth(level, cursor, x, startY, z, sizeX, sizeZ, minY);
      if (depth < minDepth) {
         return 0;
      }
      if (!looksDrilled(level, cursor, x, startY, z, sizeX, sizeZ, depth)) {
         return 0;
      }
      long key = packKey(x, startY, z, sizeX, sizeZ);
      if (!seen.add(key)) {
         return 0;
      }
      found.add(new Hole(x, startY, z, sizeX, sizeZ, depth, kind));
      return depth;
   }

   private static long packKey(int x, int y, int z, int sizeX, int sizeZ) {
      return ((long) (x & 0x3FFFF) << 36) | ((long) (y & 0xFFF) << 24)
              | ((long) (z & 0x3FFFF) << 6) | ((long) sizeX << 3) | sizeZ;
   }

   private static boolean hasSolidCeiling(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                          int x, int y, int z, int sizeX, int sizeZ) {
      for (int dx = 0; dx < sizeX; ++dx) {
         for (int dz = 0; dz < sizeZ; ++dz) {
            BlockState above = level.getBlockState(cursor.set(x + dx, y + 1, z + dz));
            if (above.isAir() || !above.blocksMotion()) {
               return false;
            }
         }
      }
      return true;
   }

   private static int measureShaftDepth(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                        int x, int startY, int z, int sizeX, int sizeZ, int minY) {
      int depth = 0;
      for (int y = startY; y >= minY; --y) {
         if (!isFootprintAir(level, cursor, x, y, z, sizeX, sizeZ)) {
            break;
         }
         ++depth;
      }
      return depth;
   }

   /** Shaft walls should be mostly solid — filters natural caves with irregular walls. */
   private static boolean looksDrilled(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                       int x, int startY, int z, int sizeX, int sizeZ, int depth) {
      int samples = 0;
      int solidWalls = 0;
      int step = Math.max(1, depth / 8);
      for (int y = startY; y > startY - depth; y -= step) {
         for (int dx = -1; dx <= sizeX; ++dx) {
            for (int dz = -1; dz <= sizeZ; ++dz) {
               boolean inside = dx >= 0 && dx < sizeX && dz >= 0 && dz < sizeZ;
               if (inside) {
                  continue;
               }
               BlockState state = level.getBlockState(cursor.set(x + dx, y, z + dz));
               ++samples;
               if (!state.isAir() && state.blocksMotion()) {
                  ++solidWalls;
               }
            }
         }
      }
      return samples > 0 && (double) solidWalls / samples >= 0.55D;
   }

   private static boolean isFootprintAir(ClientLevel level, BlockPos.MutableBlockPos cursor,
                                        int x, int y, int z, int sizeX, int sizeZ) {
      for (int dx = 0; dx < sizeX; ++dx) {
         for (int dz = 0; dz < sizeZ; ++dz) {
            if (!level.getBlockState(cursor.set(x + dx, y, z + dz)).isAir()) {
               return false;
            }
         }
      }
      return true;
   }

   public static void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack,
                             Vec3 cam, HoleEspModule module) {
      List<Hole> snapshot = cache;
      if (snapshot.isEmpty()) {
         return;
      }
      boolean tracers = module.tracers.get();
      Vector3fc forward = tracers
            ? Minecraft.getInstance().gameRenderer.getMainCamera().forwardVector()
            : null;

      for (Hole hole : snapshot) {
         int color = hole.kind() == HoleKind.SHAFT_1X1 ? HoleEspModule.COLOR_1X1 : HoleEspModule.COLOR_3X1;
         double x1 = hole.x();
         double y1 = hole.y();
         double z1 = hole.z();
         double x2 = hole.x() + hole.sizeX();
         double y2 = hole.y() + 1.0D;
         double z2 = hole.z() + hole.sizeZ();
         EspBoxRenderer.box(bufferSource, poseStack, cam, x1, y1, z1, x2, y2, z2, color, 2.0F);
         if (tracers) {
            double cx = (x1 + x2) * 0.5D;
            double cy = y1 + 0.5D;
            double cz = (z1 + z2) * 0.5D;
            EspBoxRenderer.tracer(bufferSource, poseStack, cam, forward, cx, cy, cz,
                  Colors.withAlpha(color, 0.88F), 1.15F);
         }
      }
      EspBoxRenderer.flush(bufferSource);
   }

   private enum HoleKind {
      SHAFT_1X1,
      SHAFT_3X1
   }

   private record Hole(int x, int y, int z, int sizeX, int sizeZ, int depth, HoleKind kind) {
   }
}
