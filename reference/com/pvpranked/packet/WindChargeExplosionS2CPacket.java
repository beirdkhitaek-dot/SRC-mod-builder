package com.pvpranked.packet;

import com.pvpranked.ExplosionUtil;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;

public record WindChargeExplosionS2CPacket(Vec3 center, Optional<Vec3> playerKnockback, ParticleOptions explosionParticle, Holder<SoundEvent> explosionSound)
   implements Packet<ClientGamePacketListener> {
   public static WindChargeExplosionS2CPacket read(FriendlyByteBuf buf) {
      Vec3 vec3d = ExplosionUtil.readVec3d(buf);
      Optional<Vec3> optional = buf.readOptional(ExplosionUtil::readVec3d);
      ParticleType<?> particleType = (ParticleType<?>)buf.readById(BuiltInRegistries.PARTICLE_TYPE);
      ParticleOptions particleEffect = ExplosionUtil.readParticleParameters(buf, (ParticleType<ParticleOptions>)particleType);
      Holder<SoundEvent> registryEntry = buf.readById(BuiltInRegistries.SOUND_EVENT.asHolderIdMap(), SoundEvent::readFromNetwork);
      return new WindChargeExplosionS2CPacket(vec3d, optional, particleEffect, registryEntry);
   }

   public void write(FriendlyByteBuf buf) {
      ExplosionUtil.writeVec3d(buf, this.center);
      buf.writeOptional(this.playerKnockback, ExplosionUtil::writeVec3d);
      this.explosionParticle.writeToNetwork(buf);
      buf.writeId(BuiltInRegistries.PARTICLE_TYPE, this.explosionParticle.getType());
      buf.writeId(BuiltInRegistries.SOUND_EVENT.asHolderIdMap(), this.explosionSound, (packetByteBuf, soundEvent) -> soundEvent.writeToNetwork(packetByteBuf));
   }

   public void apply(ClientGamePacketListener listener) {
      WindChargeExplosionReader.reader.onExplosion(this, listener);
   }
}
