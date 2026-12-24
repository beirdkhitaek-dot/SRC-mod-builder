package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.util.math.Direction;

record BlockAim(Direction face, float yaw, float pitch) {
   @Override
   public final String toString() {
      return "Aim[face=" + this.face + ", yaw=" + this.yaw + ", pitch=" + this.pitch + "]";
   }

   @Override
   public final int hashCode() {
      return ((0 + Objects.hashCode(this.face)) * 31 + Float.hashCode(this.yaw)) * 31 + Float.hashCode(this.pitch);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof BlockAim var2
            && Objects.equals(this.face, var2.face)
            && Float.compare(this.yaw, var2.yaw) == 0
            && Float.compare(this.pitch, var2.pitch) == 0);
   }
}
