package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.util.math.Vec3d;

record WorldTextLabel(Vec3d at, String title, double dist) {
   @Override
   public final String toString() {
      return "Label[at=" + this.at + ", title=" + this.title + ", dist=" + this.dist + "]";
   }

   @Override
   public final int hashCode() {
      return ((0 + Objects.hashCode(this.at)) * 31 + Objects.hashCode(this.title)) * 31 + Double.hashCode(this.dist);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof WorldTextLabel var2
            && Objects.equals(this.at, var2.at)
            && Objects.equals(this.title, var2.title)
            && Double.compare(this.dist, var2.dist) == 0);
   }

   public Vec3d at() {
      return this.at;
   }

   public String title() {
      return this.title;
   }
}
