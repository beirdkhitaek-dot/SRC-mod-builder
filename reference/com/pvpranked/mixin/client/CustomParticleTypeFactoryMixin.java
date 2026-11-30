package com.pvpranked.mixin.client;

import com.pvpranked.FaithfulMace;
import com.pvpranked.particle.DustPillarParticle;
import com.pvpranked.particle.GustEmitterParticle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin({ParticleEngine.class})
public abstract class CustomParticleTypeFactoryMixin {
   @Shadow
   protected abstract <T extends ParticleOptions> void method_3043(ParticleType<T> var1, ParticleProvider<T> var2);

   @Inject(
      at = {@At("HEAD")},
      method = {"registerDefaultFactories"}
   )
   private void init(CallbackInfo info) {
      this.method_3043(FaithfulMace.DUST_PILLAR, new DustPillarParticle.DustPillarFactory());
      this.method_3043(FaithfulMace.GUST_EMITTER_SMALL, new GustEmitterParticle.Factory(1.0, 3, 2));
      this.method_3043(FaithfulMace.GUST_EMITTER_LARGE, new GustEmitterParticle.Factory(3.0, 7, 0));
   }
}
