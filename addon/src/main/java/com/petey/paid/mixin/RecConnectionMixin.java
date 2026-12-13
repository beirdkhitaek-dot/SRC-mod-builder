package com.petey.paid.mixin;


import net.minecraft.network.ClientConnection;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.paid.rec.PacketRecorder;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.state.NetworkState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientConnection.class)
public abstract class RecConnectionMixin {
   @Shadow
   @Final
   private NetworkSide side;

   @Inject(
      method = {"transitionInbound"},
      at = {@At("HEAD")}
   )
   private void onTransitionInbound(NetworkState<?> var1, PacketListener var2, CallbackInfo var3) {
      if (this.side == NetworkSide.CLIENTBOUND && PacketRecorder.isRecording()) {
         PacketRecorder.recordPhaseChange(0, var1.id());
      }
   }

   @Inject(
      method = {"transitionOutbound"},
      at = {@At("HEAD")}
   )
   private void onTransitionOutbound(NetworkState<?> var1, CallbackInfo var2) {
      if (this.side == NetworkSide.CLIENTBOUND && PacketRecorder.isRecording()) {
         PacketRecorder.recordPhaseChange(1, var1.id());
      }
   }
}
