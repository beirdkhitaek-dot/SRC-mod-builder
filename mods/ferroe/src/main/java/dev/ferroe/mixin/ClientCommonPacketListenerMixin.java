package dev.ferroe.mixin;

import dev.ferroe.util.PingTracker;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public class ClientCommonPacketListenerMixin {
    @Inject(method = "handleDisconnect", at = @At("HEAD"))
    private void ferroe$resetPing(ClientboundDisconnectPacket packet, CallbackInfo ci) {
        PingTracker.reset();
    }
}
