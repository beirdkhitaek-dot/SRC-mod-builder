package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.world.gen.feature.OreFeatureConfig;
import net.minecraft.world.gen.feature.PlacedFeature;

record OreFeatureEntry(int index, PlacedFeature placed, OreFeatureConfig config, PlacementStep[] mods, int kind) {
   @Override
   public final String toString() {
      return "Ore[index=" + this.index + ", placed=" + this.placed + ", config=" + this.config + ", mods=" + this.mods + ", kind=" + this.kind + "]";
   }

   @Override
   public final int hashCode() {
      return (
               (((0 + Integer.hashCode(this.index)) * 31 + Objects.hashCode(this.placed)) * 31 + Objects.hashCode(this.config)) * 31
                  + Objects.hashCode(this.mods)
            )
            * 31
         + Integer.hashCode(this.kind);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof OreFeatureEntry var2
            && this.index == var2.index
            && Objects.equals(this.placed, var2.placed)
            && Objects.equals(this.config, var2.config)
            && Objects.equals(this.mods, var2.mods)
            && this.kind == var2.kind);
   }
}
