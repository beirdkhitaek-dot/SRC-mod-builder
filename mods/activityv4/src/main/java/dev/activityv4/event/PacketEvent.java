package dev.activityv4.event;

import net.minecraft.network.packet.Packet;

public abstract class PacketEvent
extends CancellableEvent {
    public final Packet<?> packet;

    private PacketEvent(Packet<?> packet) {
        this.packet = packet;
    }

    public static final class PacketSendEvent
    extends PacketEvent {
        public PacketSendEvent(Packet<?> packet) {
            super(packet);
        }
    }

    public static final class PacketReceiveEvent
    extends PacketEvent {
        public PacketReceiveEvent(Packet<?> packet) {
            super(packet);
        }
    }
}
