package com.petey.paid.mixin;


import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.network.PacketApplyBatcher$Entry")
public interface RecQueuedPacketAccessor {
   @Accessor("listener")
   PacketListener getListener();

   @Accessor("packet")
   Packet<?> getPacket();
}
