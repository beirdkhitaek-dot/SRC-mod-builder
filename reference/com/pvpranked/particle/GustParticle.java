package com.pvpranked.particle;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

@Environment(EnvType.CLIENT)
public class GustParticle extends TextureSheetParticle {
   private final SpriteSet spriteProvider;

   protected GustParticle(ClientLevel world, double x, double y, double z, SpriteSet spriteProvider) {
      super(world, x, y, z);
      this.spriteProvider = spriteProvider;
      this.setSpriteFromAge(spriteProvider);
      this.lifetime = 12 + this.random.nextInt(4);
      this.quadSize = 1.0F;
      this.setSize(1.0F, 1.0F);
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
   }

   public int getLightColor(float tint) {
      return 15728880;
   }

   public void tick() {
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else {
         this.setSpriteFromAge(this.spriteProvider);
      }
   }

   @Environment(EnvType.CLIENT)
   public static class Factory implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet spriteProvider;

      public Factory(SpriteSet spriteProvider) {
         this.spriteProvider = spriteProvider;
      }

      public Particle createParticle(SimpleParticleType simpleParticleType, ClientLevel clientWorld, double d, double e, double f, double g, double h, double i) {
         return new GustParticle(clientWorld, d, e, f, this.spriteProvider);
      }
   }

   @Environment(EnvType.CLIENT)
   public static class SmallGustFactory implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet field_50230;

      public SmallGustFactory(SpriteSet spriteProvider) {
         this.field_50230 = spriteProvider;
      }

      public Particle createParticle(SimpleParticleType simpleParticleType, ClientLevel clientWorld, double d, double e, double f, double g, double h, double i) {
         Particle particle = new GustParticle(clientWorld, d, e, f, this.field_50230);
         particle.scale(0.15F);
         return particle;
      }
   }
}
