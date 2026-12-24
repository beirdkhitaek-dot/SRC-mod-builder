package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.world.gen.heightprovider.HeightProvider;

record PlacementStep(PlacementModifierType step, IntProvider count, int chance, HeightProvider height) {
   @Override
   public final String toString() {
      return "Mod[step=" + this.step + ", count=" + this.count + ", chance=" + this.chance + ", height=" + this.height + "]";
   }

   @Override
   public final int hashCode() {
      return (((0 + Objects.hashCode(this.step)) * 31 + Objects.hashCode(this.count)) * 31 + Integer.hashCode(this.chance)) * 31
         + Objects.hashCode(this.height);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof PlacementStep var2
            && Objects.equals(this.step, var2.step)
            && Objects.equals(this.count, var2.count)
            && this.chance == var2.chance
            && Objects.equals(this.height, var2.height));
   }
}
