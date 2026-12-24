package com.petey.addon.modules;

import com.petey.core.esp.ChunkScanner.Consumer;
import java.util.function.LongPredicate;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;

class BaseBlockConsumer implements Consumer {
   final BaseClusterScanner owner;

   BaseBlockConsumer(BaseClusterScanner var1) {
      this.owner = var1;
   }

   public boolean wants(BlockState var1) {
      return !(!this.owner.isTrackedBlock(var1.getBlock()) && !var1.isOf(Blocks.OBSIDIAN) && !var1.isOf(Blocks.TNT));
   }

   public void found(long var1, BlockState var3) {
      if (BlockPos.unpackLongY(var1) < 0) {
         synchronized (this.owner.trackedBlocks) {
            if (this.owner.trackedBlocks.size() < 60000) {
               this.owner.trackedBlocks.put(var1, var3.getBlock());
            }
         }
      }
   }

   public void removed(long var1) {
      synchronized (this.owner.trackedBlocks) {
         this.owner.trackedBlocks.remove(var1);
      }
   }

   public void reset() {
      synchronized (this.owner.trackedBlocks) {
         this.owner.trackedBlocks.clear();
      }
   }

   public void chunkScanned(long var1, LongPredicate var3) {
   }
}
