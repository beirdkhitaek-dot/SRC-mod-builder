package com.pvpranked.mixin;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerGamePacketListenerImpl.class})
public abstract class ServerPlayNetworkHandlerClearCurrentExplosionMixin {
   @Shadow
   public ServerPlayer field_14140;

   @Inject(
      method = {"onPlayerMove"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/server/network/ServerPlayerEntity;increaseTravelMotionStats(DDD)V"
      )}
   )
   private void clearCurrentExplosion(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
      if (packet.isOnGround()
         || this.field_14140.hasLandedInFluid()
         || this.field_14140.onClimbable()
         || this.field_14140.isSpectator()
         || this.field_14140.isFallFlying()
         || this.field_14140.isAutoSpinAttack()) {
         this.field_14140.tryClearCurrentExplosion();
      }
   }
}
