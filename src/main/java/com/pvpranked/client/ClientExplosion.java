package com.pvpranked.client;

import com.pvpranked.FaithfulMace;
import com.pvpranked.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public class ClientExplosion {
    public static void handle(Network.WindBurst msg) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        Vec3 c = msg.center();
        float pitch = (1.0F + (client.level.random.nextFloat() - client.level.random.nextFloat()) * 0.2F) * 0.7F;
        client.level.playLocalSound(c.x, c.y, c.z, FaithfulMace.WIND_BURST_SOUND.get(), SoundSource.BLOCKS, 4.0F, pitch, false);
        client.level.addParticle(FaithfulMace.GUST_EMITTER_SMALL.get(), c.x, c.y, c.z, 1.0, 0.0, 0.0);
        client.player.addDeltaMovement(msg.knockback());
    }
}
