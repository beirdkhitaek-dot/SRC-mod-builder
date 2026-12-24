package com.petey.addon.modules;

import net.minecraft.block.BlockState;

interface OreWorldAccess {
   BlockState getBlockState(int var1, int var2, int var3, long var4);

   int getTopY(int var1, int var2, long var3);

   String getBiomeId(int var1, int var2, int var3, long var4);
}
