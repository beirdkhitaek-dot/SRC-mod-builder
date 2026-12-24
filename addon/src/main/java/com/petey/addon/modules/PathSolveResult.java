package com.petey.addon.modules;

import java.util.List;
import java.util.Objects;

record PathSolveResult(List moves, boolean answered) {
   @Override
   public final String toString() {
      return "Result[moves=" + this.moves + ", answered=" + this.answered + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Objects.hashCode(this.moves)) * 31 + Boolean.hashCode(this.answered);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof PathSolveResult var2 && Objects.equals(this.moves, var2.moves) && this.answered == var2.answered);
   }

   public List moves() {
      return this.moves;
   }
}
