package com.petey.addon.map;

import java.util.List;
import java.util.Objects;

record StaffRegionRow(String label, int color, List<StaffEntry> staff) {
   @Override
   public final String toString() {
      return "Row[label=" + this.label + ", color=" + this.color + ", staff=" + this.staff + "]";
   }

   @Override
   public final int hashCode() {
      return ((0 + Objects.hashCode(this.label)) * 31 + Integer.hashCode(this.color)) * 31 + Objects.hashCode(this.staff);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof StaffRegionRow var2
            && Objects.equals(this.label, var2.label)
            && this.color == var2.color
            && Objects.equals(this.staff, var2.staff));
   }
}
