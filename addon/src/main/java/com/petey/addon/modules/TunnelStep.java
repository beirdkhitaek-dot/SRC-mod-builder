package com.petey.addon.modules;

record TunnelStep(int x, int y, int z, boolean shaft, boolean pillar) {
   TunnelStep(int var1, int var2, int var3, boolean var4) {
      this(var1, var2, var3, var4, false);
   }
   @Override
   public final String toString() {
      return "Step[x=" + this.x + ", y=" + this.y + ", z=" + this.z + ", shaft=" + this.shaft + ", pillar=" + this.pillar + "]";
   }

   @Override
   public final int hashCode() {
      return ((((0 + Integer.hashCode(this.x)) * 31 + Integer.hashCode(this.y)) * 31 + Integer.hashCode(this.z)) * 31 + Boolean.hashCode(this.shaft)) * 31
         + Boolean.hashCode(this.pillar);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof TunnelStep var2
            && this.x == var2.x
            && this.y == var2.y
            && this.z == var2.z
            && this.shaft == var2.shaft
            && this.pillar == var2.pillar);
   }
}
