package com.petey.addon.staff;

import java.util.Objects;

record StaffEvent(String name, String region, int regionColor, long startNanos) {
   @Override
   public final String toString() {
      return "Card[name=" + this.name + ", region=" + this.region + ", regionColor=" + this.regionColor + ", startNanos=" + this.startNanos + "]";
   }

   @Override
   public final int hashCode() {
      return (((0 + Objects.hashCode(this.name)) * 31 + Objects.hashCode(this.region)) * 31 + Integer.hashCode(this.regionColor)) * 31
         + Long.hashCode(this.startNanos);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof StaffEvent var2
            && Objects.equals(this.name, var2.name)
            && Objects.equals(this.region, var2.region)
            && this.regionColor == var2.regionColor
            && this.startNanos == var2.startNanos);
   }

   public String name() {
      return this.name;
   }

   public String region() {
      return this.region;
   }
}
