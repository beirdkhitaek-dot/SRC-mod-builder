package com.chukl.farmfix.mixin;

import com.chukl.farmfix.FarmFix;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    /** Start of every frame: reset the per-frame entity budget. */
    @Inject(method = "render", at = @At("HEAD"))
    private void farmfix$frameStart(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        FarmFix.startFrame();
    }
}
