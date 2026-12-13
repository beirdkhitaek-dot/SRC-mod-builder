package com.petey.paid.mixin;


import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.paid.rec.PacketRecorder;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class RecMinecraftMixin {
   @Inject(
      method = {"disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V"},
      at = {@At("HEAD")}
   )
   private void onDisconnect(Screen var1, boolean var2, boolean var3, CallbackInfo var4) {
      if (PacketRecorder.isRecording()) {
         PacketRecorder.onWorldDisconnect();
      }
   }
}
