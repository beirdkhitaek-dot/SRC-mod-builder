package com.chukl.farmfix.mixin;

import com.chukl.farmfix.FarmFix;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    private void setSectionDirty(int x, int y, int z, boolean playerChanged) { }

    /** Every block change ends up here. Far sections are delayed so a piston line does not rebuild meshes every tick. */
    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"), cancellable = true)
    private void farmfix$delay(int x, int y, int z, boolean playerChanged, CallbackInfo ci) {
        if (FarmFix.delaySection(x, y, z)) ci.cancel();
    }

    /** Once per tick: let the delayed sections through. */
    @Inject(method = "compileSections", at = @At("HEAD"))
    private void farmfix$flush(Camera camera, CallbackInfo ci) {
        long[] due = FarmFix.drainDue(48);
        if (due == null) return;
        FarmFix.flushing = true;
        try {
            for (long k : due) setSectionDirty(SectionPos.x(k), SectionPos.y(k), SectionPos.z(k), false);
        } finally {
            FarmFix.flushing = false;
        }
    }
}
