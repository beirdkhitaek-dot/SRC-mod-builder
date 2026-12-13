package com.petey.addon.modules;

import java.util.List;
import java.util.Objects;

record PlannerResponse(List<PlannerMove> moves, int nodes) {
   @Override
   public final String toString() {
      return "Answer[moves=" + this.moves + ", nodes=" + this.nodes + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Objects.hashCode(this.moves)) * 31 + Integer.hashCode(this.nodes);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof PlannerResponse var2 && Objects.equals(this.moves, var2.moves) && this.nodes == var2.nodes);
   }
}
