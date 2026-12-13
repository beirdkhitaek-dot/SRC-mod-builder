package com.petey.addon.map;

import java.util.Objects;

public record StaffChange(String kind, String name, String from, String to, int ageSec) {
   @Override
   public final String toString() {
      return "Change[kind=" + this.kind + ", name=" + this.name + ", from=" + this.from + ", to=" + this.to + ", ageSec=" + this.ageSec + "]";
   }

   @Override
   public final int hashCode() {
      return ((((0 + Objects.hashCode(this.kind)) * 31 + Objects.hashCode(this.name)) * 31 + Objects.hashCode(this.from)) * 31 + Objects.hashCode(this.to))
            * 31
         + Integer.hashCode(this.ageSec);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof StaffChange var2
            && Objects.equals(this.kind, var2.kind)
            && Objects.equals(this.name, var2.name)
            && Objects.equals(this.from, var2.from)
            && Objects.equals(this.to, var2.to)
            && this.ageSec == var2.ageSec);
   }

   public String kind() {
      return this.kind;
   }

   public String name() {
      return this.name;
   }

   public String from() {
      return this.from;
   }

   public String to() {
      return this.to;
   }
}
