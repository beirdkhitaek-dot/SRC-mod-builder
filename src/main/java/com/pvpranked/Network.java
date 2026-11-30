package com.pvpranked;

import com.pvpranked.client.ClientExplosion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class Network {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            FaithfulMace.id("main"), () -> "1", "1"::equals, "1"::equals);

    public record WindBurst(Vec3 center, Vec3 knockback) {}

    static void register() {
        CHANNEL.messageBuilder(WindBurst.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> {
                    write(buf, msg.center());
                    write(buf, msg.knockback());
                })
                .decoder(buf -> new WindBurst(
                        new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                        new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble())))
                .consumerMainThread((msg, ctx) ->
                        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientExplosion.handle(msg)))
                .add();
    }

    private static void write(net.minecraft.network.FriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x);
        buf.writeDouble(v.y);
        buf.writeDouble(v.z);
    }

    public static void send(ServerPlayer player, Vec3 center, Optional<Vec3> knockback) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new WindBurst(center, knockback.orElse(Vec3.ZERO)));
    }
}
