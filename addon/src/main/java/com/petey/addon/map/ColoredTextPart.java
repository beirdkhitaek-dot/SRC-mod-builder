package com.petey.addon.map;

import java.util.Objects;

record ColoredTextPart(String text, int argb) {
   @Override
   public final String toString() {
      return "Part[text=" + this.text + ", argb=" + this.argb + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Objects.hashCode(this.text)) * 31 + Integer.hashCode(this.argb);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof ColoredTextPart var2 && Objects.equals(this.text, var2.text) && this.argb == var2.argb);
   }

   public String text() {
      return this.text;
   }
}
