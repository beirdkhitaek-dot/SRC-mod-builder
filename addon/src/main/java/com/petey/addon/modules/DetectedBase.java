package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.util.math.BlockPos;

record DetectedBase(BlockPos at, String labels, boolean griefed, String griefSigns, int blocks) {
   @Override
   public final String toString() {
      return "Base[at="
         + this.at
         + ", labels="
         + this.labels
         + ", griefed="
         + this.griefed
         + ", griefSigns="
         + this.griefSigns
         + ", blocks="
         + this.blocks
         + "]";
   }

   @Override
   public final int hashCode() {
      return (
               (((0 + Objects.hashCode(this.at)) * 31 + Objects.hashCode(this.labels)) * 31 + Boolean.hashCode(this.griefed)) * 31
                  + Objects.hashCode(this.griefSigns)
            )
            * 31
         + Integer.hashCode(this.blocks);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof DetectedBase var2
            && Objects.equals(this.at, var2.at)
            && Objects.equals(this.labels, var2.labels)
            && this.griefed == var2.griefed
            && Objects.equals(this.griefSigns, var2.griefSigns)
            && this.blocks == var2.blocks);
   }

   public BlockPos at() {
      return this.at;
   }

   public String labels() {
      return this.labels;
   }

   public String griefSigns() {
      return this.griefSigns;
   }
}
