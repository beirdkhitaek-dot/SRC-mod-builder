package com.pvpranked;

import com.pvpranked.packet.WindChargeExplosionReader;
import com.pvpranked.packet.WindChargeExplosionS2CPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class ClientWindChargeExplosionReader extends WindChargeExplosionReader {
   @Override
   public void onExplosion(WindChargeExplosionS2CPacket packet, ClientGamePacketListener listener) {
      Minecraft client = Minecraft.getInstance();
      PacketUtils.ensureRunningOnSameThread(packet, listener, client);
      Vec3 vec3d = packet.center();
      client.level
         .playLocalSound(
            vec3d.x(),
            vec3d.y(),
            vec3d.z(),
            (SoundEvent)packet.explosionSound().value(),
            SoundSource.BLOCKS,
            4.0F,
            (1.0F + (client.level.random.nextFloat() - client.level.random.nextFloat()) * 0.2F) * 0.7F,
            false
         );
      client.level.addParticle(packet.explosionParticle(), vec3d.x(), vec3d.y(), vec3d.z(), 1.0, 0.0, 0.0);
      packet.playerKnockback().ifPresent(client.player::addDeltaMovement);
   }
}
