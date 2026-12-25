package dev.activityv4.mixin;

import dev.activityv4.debug.DebugBase;
import dev.activityv4.event.EventBus;
import dev.activityv4.event.PacketEvent;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={ClientConnection.class})
public abstract class ClientConnectionMixin {
    @Inject(method={"handlePacket(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;)V"}, at={@At(value="HEAD")}, cancellable=true)
    private static void specterplus$receive(Packet<?> packet, PacketListener listener, CallbackInfo callbackInfo) {
        DebugBase.receive(packet);
        if (EventBus.hasListeners(PacketEvent.PacketReceiveEvent.class) && EventBus.post(new PacketEvent.PacketReceiveEvent(packet)).isCancelled()) {
            callbackInfo.cancel();
        }
    }

    @Inject(method={"send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V"}, at={@At(value="HEAD")}, cancellable=true)
    private void specterplus$send(Packet<?> packet, @Nullable ChannelFutureListener sendListener, boolean flush, CallbackInfo callbackInfo) {
        DebugBase.send(packet);
        if (EventBus.hasListeners(PacketEvent.PacketSendEvent.class) && EventBus.post(new PacketEvent.PacketSendEvent(packet)).isCancelled()) {
            callbackInfo.cancel();
        }
    }
}
