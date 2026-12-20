package com.chukl.farmfix.mixin;

import com.chukl.farmfix.FarmFix;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
    /** Far items / TNT / XP orbs are not drawn, so their client-side movement and collisions are skipped too. */
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void farmfix$skipFar(Entity entity, CallbackInfo ci) {
        if (FarmFix.skipTick(entity)) ci.cancel();
    }
}
