package com.petey.addon.modules;

import com.petey.core.esp.ChunkScanner.Consumer;
import java.util.function.LongPredicate;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

class TunnelBlockConsumer implements Consumer {
   final TunnelFlyModule module;

   TunnelBlockConsumer(TunnelFlyModule var1) {
      this.module = var1;
   }

   public boolean wants(BlockState var1) {
      return this.module.f_125.containsKey(var1.getBlock());
   }

   public void found(long var1, BlockState var3) {
      if (BlockPos.unpackLongY(var1) < 0 && this.module.f_126.size() < 30000) {
         this.module.f_126.put(var1, var3.getBlock());
      }
   }

   public void removed(long var1) {
      this.module.f_126.remove(var1);
   }

   public void reset() {
   }

   public void chunkScanned(long var1, LongPredicate var3) {
   }
}
