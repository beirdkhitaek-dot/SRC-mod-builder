package dev.ferroe.mixin;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.donut.SpawnerProtectModule;
import dev.ferroe.module.modules.donut.SusChunkFinderModule;
import dev.ferroe.module.modules.misc.FreecamModule;
import dev.ferroe.module.modules.misc.NameProtectModule;
import dev.ferroe.util.PingTracker;
import dev.ferroe.util.TpsTracker;
import dev.ferroe.render.PistonFlashTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPacketListener.class})
public class ClientPacketListenerMixin {
   private static final ThreadLocal<Boolean> OUTBOUND_GUARD = ThreadLocal.withInitial(() -> false);

   @Inject(
      method = {"handleSetTime"},
      at = {@At("HEAD")}
   )
   private void FerroeClient$trackTps(ClientboundSetTimePacket packet, CallbackInfo ci) {
      TpsTracker.onTimePacket();
   }

   @Inject(method = "tick", at = @At("TAIL"))
   private void ferroe$trackPing(CallbackInfo ci) {
      PingTracker.tick((ClientPacketListener) (Object) this);
   }

   @Inject(method = "handlePongResponse", at = @At("HEAD"))
   private void ferroe$onPongResponse(ClientboundPongResponsePacket packet, CallbackInfo ci) {
      PingTracker.onPongResponse(packet);
   }

   /** Donut/freecam servers push chunk center back to the body — override to the camera. */
   @Inject(method = "handleSetChunkCacheCenter", at = @At("TAIL"))
   private void ferroeclient$freecamChunkCenter(ClientboundSetChunkCacheCenterPacket packet, CallbackInfo ci) {
      FreecamModule freecam = FreecamModule.get();
      if (freecam != null && freecam.isActive()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            freecam.reapplyChunkLoading(mc);
         }
      }
   }

   /** Keep expanded freecam view radius when the server shrinks it. */
   @Inject(method = "handleSetChunkCacheRadius", at = @At("TAIL"))
   private void ferroeclient$freecamChunkRadius(ClientboundSetChunkCacheRadiusPacket packet, CallbackInfo ci) {
      FreecamModule freecam = FreecamModule.get();
      if (freecam != null && freecam.isActive()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            freecam.reapplyChunkLoading(mc);
         }
      }
   }

   /** Unprotect aliases, then run fake-economy intercepts, then resend if rewritten. */
   @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
   private void ferroeclient$onSendCommand(String command, CallbackInfo ci) {
      if (OUTBOUND_GUARD.get()) {
         return;
      }
      String rewritten = unprotectOutbound(command);
      ModuleManager modules = FerroeClient.modules();
      if (modules != null) {
         try {
            if (modules.fakePay != null && modules.fakePay.tryIntercept(rewritten)) {
               ci.cancel();
               return;
            }
         } catch (Exception ignored) {
         }
      }
      if (!rewritten.equals(command)) {
         OUTBOUND_GUARD.set(true);
         try {
            ((ClientPacketListener) (Object) this).sendCommand(rewritten);
         } finally {
            OUTBOUND_GUARD.set(false);
         }
         ci.cancel();
      }
   }

   @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
   private void ferroeclient$onSendChat(String message, CallbackInfo ci) {
      if (OUTBOUND_GUARD.get()) {
         return;
      }
      String rewritten = unprotectOutbound(message);
      if (!rewritten.equals(message)) {
         OUTBOUND_GUARD.set(true);
         try {
            ((ClientPacketListener) (Object) this).sendChat(rewritten);
         } finally {
            OUTBOUND_GUARD.set(false);
         }
         ci.cancel();
      }
   }

   private static String unprotectOutbound(String text) {
      ModuleManager modules = FerroeClient.modules();
      if (modules == null || modules.nameProtect == null || !modules.nameProtect.isEnabled()) {
         return text;
      }
      try {
         return modules.nameProtect.unprotectOutbound(text);
      } catch (Exception e) {
         return text;
      }
   }

   private static SpawnerProtectModule spawnerProtect() {
      ModuleManager modules = FerroeClient.modules();
      return modules != null ? modules.spawnerProtect : null;
   }

   private static SusChunkFinderModule ferroeclient$susChunkFinder() {
      ModuleManager modules = FerroeClient.modules();
      return modules != null ? modules.susChunkFinder : null;
   }

   /**
    * Storage ESP shows pistons only while they are firing.
    */
   private static void ferroeclient$reportActivity(BlockPos pos, BlockState state) {
      PistonFlashTracker.onBlockChange(pos, state);
   }

   @Inject(
      method = {"handleBlockDestruction"},
      at = {@At("HEAD")}
   )
   private void FerroeClient$spawnerProtectDestruction(ClientboundBlockDestructionPacket packet, CallbackInfo ci) {
      SpawnerProtectModule sp = spawnerProtect();
      if (sp != null && sp.isEnabled() && Minecraft.getInstance().isSameThread()) {
         try {
            sp.onBlockDestructionPacket(packet.getId(), packet.getPos());
         } catch (Exception var5) {
         }

      }
   }

   @Inject(
      method = {"handleBlockUpdate"},
      at = {@At("HEAD")}
   )
   private void FerroeClient$spawnerProtectBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
      ferroeclient$reportActivity(packet.getPos(), packet.getBlockState());
      BlockPos pos = packet.getPos();
      SusChunkFinderModule sus = ferroeclient$susChunkFinder();
      if (sus != null && sus.isEnabled() && Minecraft.getInstance().isSameThread()) {
         try {
            sus.onServerBlockChange(pos.getX(), pos.getY(), pos.getZ());
         } catch (Exception ignored) {
         }
      }
      SpawnerProtectModule sp = spawnerProtect();
      if (sp != null && sp.isEnabled() && sp.detectBlockUpdatesEnabled() && Minecraft.getInstance().isSameThread()) {
         try {
            sp.onServerBlockUpdate(packet.getPos(), packet.getBlockState(), false);
         } catch (Exception var5) {
         }

      }
   }

   @Inject(
      method = {"handleChunkBlocksUpdate"},
      at = {@At("HEAD")}
   )
   private void FerroeClient$spawnerProtectSectionUpdate(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
      try {
         packet.runUpdates(ClientPacketListenerMixin::ferroeclient$reportActivity);
      } catch (Exception ignored) {
      }
      SusChunkFinderModule sus = ferroeclient$susChunkFinder();
      if (sus != null && sus.isEnabled() && Minecraft.getInstance().isSameThread()) {
         try {
            packet.runUpdates((pos, state) -> sus.onServerBlockChange(pos.getX(), pos.getY(), pos.getZ()));
         } catch (Exception ignored) {
         }
      }
      SpawnerProtectModule sp = spawnerProtect();
      if (sp != null && sp.isEnabled() && sp.detectBlockUpdatesEnabled() && Minecraft.getInstance().isSameThread()) {
         try {
            packet.runUpdates((pos, state) -> sp.onServerBlockUpdate(pos, state, true));
         } catch (Exception var5) {
         }

      }
   }
}
