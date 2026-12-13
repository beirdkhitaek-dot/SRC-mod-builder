package com.petey.addon.modules;

import java.util.Objects;

record StaffSighting(String name, int region, String regionName, int ageSec) {
   @Override
   public final String toString() {
      return "Sighting[name=" + this.name + ", region=" + this.region + ", regionName=" + this.regionName + ", ageSec=" + this.ageSec + "]";
   }

   @Override
   public final int hashCode() {
      return (((0 + Objects.hashCode(this.name)) * 31 + Integer.hashCode(this.region)) * 31 + Objects.hashCode(this.regionName)) * 31
         + Integer.hashCode(this.ageSec);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof StaffSighting var2
            && Objects.equals(this.name, var2.name)
            && this.region == var2.region
            && Objects.equals(this.regionName, var2.regionName)
            && this.ageSec == var2.ageSec);
   }
}
