package com.petey.paid.mixin;


import net.minecraft.network.handler.DecoderHandler;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.paid.rec.PacketRecorder;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.state.NetworkState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DecoderHandler.class)
public abstract class RecPacketDecoderMixin {
   @Shadow
   @Final
   private NetworkState<?> state;

   @Inject(
      method = {"decode"},
      at = {@At("HEAD")}
   )
   private void onDecodeHead(ChannelHandlerContext var1, ByteBuf var2, List<Object> var3, CallbackInfo var4) {
      if (this.state.side() == NetworkSide.CLIENTBOUND && PacketRecorder.isRecording()) {
         PacketRecorder.recordClientbound(this.state.id(), var2);
      }
   }
}
