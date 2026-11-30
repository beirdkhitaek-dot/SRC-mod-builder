package com.pvpranked.mixin;

import com.pvpranked.PlayerEntityMaceInterface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerPlayer.class})
public abstract class ServerPlayerParticleMixin implements PlayerEntityMaceInterface {
   @Inject(
      method = {"fall"},
      at = {@At("HEAD")}
   )
   private void addParticleFromMace(double heightDifference, boolean onGround, BlockState state, BlockPos landedPosition, CallbackInfo ci) {
      ServerPlayer thiscast = (ServerPlayer)this;
      if (this.spawnExtraParticlesOnFall() && onGround && thiscast.fallDistance > 0.0F) {
         Vec3 vec3d = landedPosition.getCenter().add(0.0, 0.5, 0.0);
         int i = (int)Mth.clamp(50.0F * thiscast.fallDistance, 0.0F, 200.0F);
         thiscast.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), vec3d.x, vec3d.y, vec3d.z, i, 0.3F, 0.3F, 0.3F, 0.15F);
         this.setSpawnExtraParticlesOnFall(false);
      }
   }
}
