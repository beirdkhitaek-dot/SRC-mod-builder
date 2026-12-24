package com.petey.paid.mixin;


import net.minecraft.network.handler.EncoderHandler;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.paid.rec.PacketRecorder;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.state.NetworkState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EncoderHandler.class)
public abstract class RecPacketEncoderMixin {
   @Shadow
   @Final
   private NetworkState<?> state;

   @Inject(
      method = {"encode"},
      at = {@At("RETURN")}
   )
   private void onEncodeReturn(ChannelHandlerContext var1, Packet<?> var2, ByteBuf var3, CallbackInfo var4) {
      if (this.state.side() == NetworkSide.SERVERBOUND && PacketRecorder.isRecording()) {
         PacketRecorder.recordServerbound(this.state.id(), var3);
      }
   }
}
