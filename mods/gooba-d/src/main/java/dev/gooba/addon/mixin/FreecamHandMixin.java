package dev.gooba.addon.mixin;

import dev.gooba.addon.modules.GoobaFreecam;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class FreecamHandMixin {
    /** Freecam: hide the hand when show-hands is off. */
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void gooba$hideHand(float tickProgress, boolean sleeping, org.joml.Matrix4f matrix, CallbackInfo ci) {
        GoobaFreecam fc = GoobaFreecam.get();
        if (fc != null && fc.detached() && !fc.showHands()) ci.cancel();
    }
}
