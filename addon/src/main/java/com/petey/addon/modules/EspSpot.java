package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.util.math.Vec3d;

record EspSpot(Vec3d at, String title) {
   @Override
   public final String toString() {
      return "Spot[at=" + this.at + ", title=" + this.title + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Objects.hashCode(this.at)) * 31 + Objects.hashCode(this.title);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof EspSpot var2 && Objects.equals(this.at, var2.at) && Objects.equals(this.title, var2.title));
   }

   public Vec3d at() {
      return this.at;
   }

   public String title() {
      return this.title;
   }
}
