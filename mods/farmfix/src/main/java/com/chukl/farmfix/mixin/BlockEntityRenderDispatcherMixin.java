package com.chukl.farmfix.mixin;

import com.chukl.farmfix.FarmFix;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {
    /** Chests, signs, spawners, banners... far away: no render state means nothing is drawn. */
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void farmfix$cull(BlockEntity be, float partialTick, ModelFeatureRenderer.CrumblingOverlay overlay,
                              CallbackInfoReturnable<BlockEntityRenderState> cir) {
        if (FarmFix.hideBlockEntityAt(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 0.5, be.getBlockPos().getZ() + 0.5)) {
            cir.setReturnValue(null);
        }
    }
}
