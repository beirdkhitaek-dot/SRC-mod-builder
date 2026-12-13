package com.petey.addon.modules;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

final class HiddenActivityEntry {
   final HiddenEspSource trigger;
   final BlockPos pos;
   BlockState ghostState;
   String hint;
   long lastSeenMs;
   boolean visible;
   int missedChecks;

   HiddenActivityEntry(HiddenEspSource var1, BlockPos var2, long var3) {
      this.trigger = var1;
      this.pos = var2;
      this.lastSeenMs = var3;
   }
}
