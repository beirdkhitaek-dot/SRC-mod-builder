package com.petey.addon.modules;

record RecentClick(long pos, long ms) {
   @Override
   public final String toString() {
      return "Click[pos=" + this.pos + ", ms=" + this.ms + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Long.hashCode(this.pos)) * 31 + Long.hashCode(this.ms);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof RecentClick var2 && this.pos == var2.pos && this.ms == var2.ms);
   }
}
