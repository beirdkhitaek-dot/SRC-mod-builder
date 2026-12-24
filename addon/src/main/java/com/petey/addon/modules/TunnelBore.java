package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.Axis;

record TunnelBore(BlockPos cell, Axis axis, int lo, int hi, int wide) {
   @Override
   public final String toString() {
      return "Bore[cell=" + this.cell + ", axis=" + this.axis + ", lo=" + this.lo + ", hi=" + this.hi + ", wide=" + this.wide + "]";
   }

   @Override
   public final int hashCode() {
      return ((((0 + Objects.hashCode(this.cell)) * 31 + Objects.hashCode(this.axis)) * 31 + Integer.hashCode(this.lo)) * 31 + Integer.hashCode(this.hi)) * 31
         + Integer.hashCode(this.wide);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof TunnelBore var2
            && Objects.equals(this.cell, var2.cell)
            && Objects.equals(this.axis, var2.axis)
            && this.lo == var2.lo
            && this.hi == var2.hi
            && this.wide == var2.wide);
   }

   public BlockPos cell() {
      return this.cell;
   }

   public Axis axis() {
      return this.axis;
   }
}
