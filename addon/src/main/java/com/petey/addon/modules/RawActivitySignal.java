package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

record RawActivitySignal(HiddenEspSource sig, BlockPos pos, BlockState ghost, String hint) {
   @Override
   public final String toString() {
      return "Raw[sig=" + this.sig + ", pos=" + this.pos + ", ghost=" + this.ghost + ", hint=" + this.hint + "]";
   }

   @Override
   public final int hashCode() {
      return (((0 + Objects.hashCode(this.sig)) * 31 + Objects.hashCode(this.pos)) * 31 + Objects.hashCode(this.ghost)) * 31 + Objects.hashCode(this.hint);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof RawActivitySignal var2
            && Objects.equals(this.sig, var2.sig)
            && Objects.equals(this.pos, var2.pos)
            && Objects.equals(this.ghost, var2.ghost)
            && Objects.equals(this.hint, var2.hint));
   }

   public HiddenEspSource sig() {
      return this.sig;
   }

   public BlockPos pos() {
      return this.pos;
   }

   public BlockState ghost() {
      return this.ghost;
   }

   public String hint() {
      return this.hint;
   }
}
