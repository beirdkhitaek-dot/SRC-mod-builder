package com.petey.addon.map;

import java.util.Objects;

public record StaffEntry(String name, int region, String regionName, boolean old) {
   @Override
   public final String toString() {
      return "Staff[name=" + this.name + ", region=" + this.region + ", regionName=" + this.regionName + ", old=" + this.old + "]";
   }

   @Override
   public final int hashCode() {
      return (((0 + Objects.hashCode(this.name)) * 31 + Integer.hashCode(this.region)) * 31 + Objects.hashCode(this.regionName)) * 31
         + Boolean.hashCode(this.old);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof StaffEntry var2
            && Objects.equals(this.name, var2.name)
            && this.region == var2.region
            && Objects.equals(this.regionName, var2.regionName)
            && this.old == var2.old);
   }

   public String name() {
      return this.name;
   }

   public String regionName() {
      return this.regionName;
   }
}
