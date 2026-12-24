package com.petey.addon.modules;

import com.petey.core.esp.BlockLayer.Palette;

class OreLayerPalette implements Palette {
   OreLayerPalette(OreSimMinerModule var1) {
   }

   public int color(Object var1) {
      return OreSimMinerModule.ORE_COLORS[(Integer)var1];
   }

   public int tracerColor(Object var1) {
      return 0;
   }
}
