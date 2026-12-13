package com.petey.addon.modules;

record SimulatedOre(long pos, int kind) {
   @Override
   public final String toString() {
      return "Found[pos=" + this.pos + ", kind=" + this.kind + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Long.hashCode(this.pos)) * 31 + Integer.hashCode(this.kind);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof SimulatedOre var2 && this.pos == var2.pos && this.kind == var2.kind);
   }
}
