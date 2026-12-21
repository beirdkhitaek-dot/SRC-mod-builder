package dev.ferroe.mixin;

import dev.ferroe.module.modules.donut.ServerLightCache;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public class LightPacketMixin {
   /** Keep light data always; analyse only while Sus Chunk Finder is on. */
   @Inject(
      method = {"handleLightUpdatePacket"},
      at = {@At("TAIL")}
   )
   private void FerroeClient$captureLightUpdate(ClientboundLightUpdatePacket packet, CallbackInfo ci) {
      ServerLightCache.get().ingest(packet.getX(), packet.getZ(), packet.getLightData(),
            Minecraft.getInstance().level, wantsLightCapture());
      // Standalone light updates only — chunk-load light is handled separately.
      notifyChunkFinderLight(packet.getX(), packet.getZ());
   }

   @Inject(
      method = {"handleLevelChunkWithLight"},
      at = {@At("TAIL")}
   )
   private void FerroeClient$captureChunkLight(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
      ServerLightCache.get().ingest(packet.getX(), packet.getZ(), packet.getLightData(),
            Minecraft.getInstance().level, wantsLightCapture());
   }

   private static boolean wantsLightCapture() {
      dev.ferroe.module.ModuleManager modules = dev.ferroe.FerroeClient.modules();
      return modules != null && modules.susChunkFinder != null && modules.susChunkFinder.isEnabled();
   }

   private static void notifyChunkFinderLight(int chunkX, int chunkZ) {
      dev.ferroe.module.ModuleManager modules = dev.ferroe.FerroeClient.modules();
      if (modules != null && modules.chunkFinder != null && modules.chunkFinder.isEnabled()) {
         modules.chunkFinder.onLightUpdate(chunkX, chunkZ);
      }
   }
}
