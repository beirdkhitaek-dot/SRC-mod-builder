package com.petey.addon.modules;

import java.util.Objects;

record SessionEvent(String kind, int x, int y, int z, String info, int tick) {
   @Override
   public final String toString() {
      return "Ev[kind=" + this.kind + ", x=" + this.x + ", y=" + this.y + ", z=" + this.z + ", info=" + this.info + ", tick=" + this.tick + "]";
   }

   @Override
   public final int hashCode() {
      return (
               ((((0 + Objects.hashCode(this.kind)) * 31 + Integer.hashCode(this.x)) * 31 + Integer.hashCode(this.y)) * 31 + Integer.hashCode(this.z)) * 31
                  + Objects.hashCode(this.info)
            )
            * 31
         + Integer.hashCode(this.tick);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof SessionEvent var2
            && Objects.equals(this.kind, var2.kind)
            && this.x == var2.x
            && this.y == var2.y
            && this.z == var2.z
            && Objects.equals(this.info, var2.info)
            && this.tick == var2.tick);
   }

   public String kind() {
      return this.kind;
   }

   public String info() {
      return this.info;
   }
}
