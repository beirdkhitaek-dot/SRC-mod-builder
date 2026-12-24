package com.petey.addon.modules;

import java.util.Objects;
import net.minecraft.client.render.VertexConsumer;

record FadedVertexConsumer(VertexConsumer delegate, float alpha) implements VertexConsumer {
   public VertexConsumer vertex(float var1, float var2, float var3) {
      this.delegate.vertex(var1, var2, var3);
      return this;
   }

   public VertexConsumer color(int var1, int var2, int var3, int var4) {
      this.delegate.color(var1, var2, var3, Math.max(0, Math.min(255, Math.round(var4 * this.alpha))));
      return this;
   }

   public VertexConsumer color(int var1) {
      int var2 = Math.max(0, Math.min(255, Math.round((var1 >>> 24) * this.alpha)));
      this.delegate.color(var2 << 24 | var1 & 16777215);
      return this;
   }

   public VertexConsumer texture(float var1, float var2) {
      this.delegate.texture(var1, var2);
      return this;
   }

   public VertexConsumer overlay(int var1, int var2) {
      this.delegate.overlay(var1, var2);
      return this;
   }

   public VertexConsumer light(int var1, int var2) {
      this.delegate.light(var1, var2);
      return this;
   }

   public VertexConsumer normal(float var1, float var2, float var3) {
      this.delegate.normal(var1, var2, var3);
      return this;
   }

   public VertexConsumer lineWidth(float var1) {
      this.delegate.lineWidth(var1);
      return this;
   }

   @Override
   public final String toString() {
      return "FadedConsumer[d=" + this.delegate + ", a=" + this.alpha + "]";
   }

   @Override
   public final int hashCode() {
      return (0 + Objects.hashCode(this.delegate)) * 31 + Float.hashCode(this.alpha);
   }

   @Override
   public final boolean equals(Object var1) {
      return (var1 instanceof FadedVertexConsumer var2 && Objects.equals(this.delegate, var2.delegate) && Float.compare(this.alpha, var2.alpha) == 0);
   }
}
