package com.pvpranked.mixin;

import com.pvpranked.PlayerEntityMaceInterface;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V"))
    private void faithfulmace$moved(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        boolean inFluid = player.getDeltaMovement().y < 1.0E-5 && (player.isInWaterOrBubble() || player.isInLava());
        if (packet.isOnGround() || inFluid || player.onClimbable() || player.isSpectator()
                || player.isFallFlying() || player.isAutoSpinAttack()) {
            ((PlayerEntityMaceInterface) player).faithfulmace$clear();
        }
    }
}
