package com.petey.paid.mixin;


import net.minecraft.network.PacketApplyBatcher;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.paid.rec.PacketRecorder;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PacketApplyBatcher.class)
public abstract class RecPacketProcessorMixin {
   @Inject(
      method = {"apply"},
      at = {@At("HEAD")}
   )
   private void onApplyHead(CallbackInfo var1) {
      if (PacketRecorder.isRecording() && MinecraftClient.getInstance().isOnThread()) {
         PacketRecorder.onPacketBatchApplied();
      }
   }
}
