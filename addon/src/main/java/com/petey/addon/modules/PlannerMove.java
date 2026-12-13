package com.petey.addon.modules;

record PlannerMove(int x, int y, int z, boolean shaft) {
   @Override
   public final String toString() {
      return "Move[x=" + this.x + ", y=" + this.y + ", z=" + this.z + ", shaft=" + this.shaft + "]";
   }

   @Override
   public final int hashCode() {
      return (((0 + Integer.hashCode(this.x)) * 31 + Integer.hashCode(this.y)) * 31 + Integer.hashCode(this.z)) * 31 + Boolean.hashCode(this.shaft);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof PlannerMove var2 && this.x == var2.x && this.y == var2.y && this.z == var2.z && this.shaft == var2.shaft);
   }
}
