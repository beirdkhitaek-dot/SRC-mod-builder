package com.petey.addon.map;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public record StaffPanelModel(List<StaffEntry> staff, int myRegion, String status, boolean statusBad, StaffChange change, int textPx, Set<String> flash, float pulse) {
   @Override
   public final String toString() {
      return "Model[staff="
         + this.staff
         + ", myRegion="
         + this.myRegion
         + ", status="
         + this.status
         + ", statusBad="
         + this.statusBad
         + ", change="
         + this.change
         + ", textPx="
         + this.textPx
         + ", flash="
         + this.flash
         + ", pulse="
         + this.pulse
         + "]";
   }

   @Override
   public final int hashCode() {
      return (
               (
                        (
                                 (
                                          (((0 + Objects.hashCode(this.staff)) * 31 + Integer.hashCode(this.myRegion)) * 31 + Objects.hashCode(this.status))
                                                * 31
                                             + Boolean.hashCode(this.statusBad)
                                       )
                                       * 31
                                    + Objects.hashCode(this.change)
                              )
                              * 31
                           + Integer.hashCode(this.textPx)
                     )
                     * 31
                  + Objects.hashCode(this.flash)
            )
            * 31
         + Float.hashCode(this.pulse);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof StaffPanelModel var2
            && Objects.equals(this.staff, var2.staff)
            && this.myRegion == var2.myRegion
            && Objects.equals(this.status, var2.status)
            && this.statusBad == var2.statusBad
            && Objects.equals(this.change, var2.change)
            && this.textPx == var2.textPx
            && Objects.equals(this.flash, var2.flash)
            && Float.compare(this.pulse, var2.pulse) == 0);
   }
}
