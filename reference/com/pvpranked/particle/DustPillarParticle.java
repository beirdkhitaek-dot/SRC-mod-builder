package com.pvpranked.particle;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

@Environment(EnvType.CLIENT)
public class DustPillarParticle {
   @Nullable
   static TerrainParticle create(
      BlockParticleOption parameters, ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ
   ) {
      BlockState blockState = parameters.getState();
      return !blockState.isAir() && !blockState.is(Blocks.MOVING_PISTON) && blockState.shouldSpawnParticlesOnBreak()
         ? new TerrainParticle(world, x, y, z, velocityX, velocityY, velocityZ, blockState)
         : null;
   }

   @Environment(EnvType.CLIENT)
   public static class DustPillarFactory implements ParticleProvider<BlockParticleOption> {
      @Nullable
      public Particle createParticle(
         BlockParticleOption blockStateParticleEffect, ClientLevel clientWorld, double d, double e, double f, double g, double h, double i
      ) {
         Particle particle = DustPillarParticle.create(blockStateParticleEffect, clientWorld, d, e, f, g, h, i);
         if (particle != null) {
            particle.setParticleSpeed(
               clientWorld.random.nextGaussian() / 30.0, h + clientWorld.random.nextGaussian() / 2.0, clientWorld.random.nextGaussian() / 30.0
            );
            particle.setLifetime(clientWorld.random.nextInt(20) + 20);
         }

         return particle;
      }
   }
}
