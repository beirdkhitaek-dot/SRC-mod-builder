package dev.ferroe.module.modules.donut.dig;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.client.multiplayer.ClientLevel;

/** Counts filled inventory slots in nearby storage block entities (chunk-based, not volume scan). */
public final class BaseFinderStorageScan {
   private BaseFinderStorageScan() {
   }

   public static int countFilledSlots(ClientLevel level, BlockPos center, int horizontalRange, int verticalRange) {
      if (level == null || center == null) {
         return 0;
      }
      int hr = Math.max(4, horizontalRange);
      int vr = Math.max(4, verticalRange);
      int minX = center.getX() - hr;
      int maxX = center.getX() + hr;
      int minY = center.getY() - vr;
      int maxY = center.getY() + vr;
      int minZ = center.getZ() - hr;
      int maxZ = center.getZ() + hr;

      int minChunkX = minX >> 4;
      int maxChunkX = maxX >> 4;
      int minChunkZ = minZ >> 4;
      int maxChunkZ = maxZ >> 4;

      int total = 0;
      for (int cx = minChunkX; cx <= maxChunkX; ++cx) {
         for (int cz = minChunkZ; cz <= maxChunkZ; ++cz) {
            LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
            if (chunk == null) {
               continue;
            }
            Map<BlockPos, BlockEntity> entities = chunk.getBlockEntities();
            if (entities == null || entities.isEmpty()) {
               continue;
            }
            for (Map.Entry<BlockPos, BlockEntity> e : entities.entrySet()) {
               BlockPos pos = e.getKey();
               if (pos.getX() < minX || pos.getX() > maxX
                     || pos.getY() < minY || pos.getY() > maxY
                     || pos.getZ() < minZ || pos.getZ() > maxZ) {
                  continue;
               }
               total += slotsWithItems(e.getValue());
            }
         }
      }
      return total;
   }

   private static int slotsWithItems(BlockEntity be) {
      if (!(be instanceof Container container)) {
         return 0;
      }
      int filled = 0;
      int size = container.getContainerSize();
      for (int i = 0; i < size; ++i) {
         if (!container.getItem(i).isEmpty()) {
            ++filled;
         }
      }
      return filled;
   }
}
