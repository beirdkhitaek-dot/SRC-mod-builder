package dev.activityv4.mixin;

import dev.activityv4.ExplorationInit;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={ClientPlayNetworkHandler.class})
abstract class RtpArrivalMixin {
    RtpArrivalMixin() {
    }

    @Inject(method={"onPlayerPositionLook"}, at={@At(value="RETURN")})
    private void activityv4$rtpArrival(PlayerPositionLookS2CPacket packet, CallbackInfo callbackInfo) {
        ExplorationInit.teleportApplied((ClientPlayNetworkHandler)((Object)this));
    }
}
