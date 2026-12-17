package dev.turbocraft.mixin;

import dev.turbocraft.core.BlockEntityCuller;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Block entity culling. {@code tryExtractRenderState} already returns null in vanilla when a block entity has
 * no renderer or nothing to draw, so returning null here is a path the caller handles.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityCullMixin {
	@Inject(method = "prepare(Lnet/minecraft/client/Camera;)V", at = @At("HEAD"))
	private void turbocraft$camera(Camera camera, CallbackInfo ci) {
		var pos = camera.position();
		BlockEntityCuller.setCamera(pos.x(), pos.y(), pos.z());
	}

	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
	private void turbocraft$cull(BlockEntity blockEntity, float partialTick,
								 ModelFeatureRenderer.CrumblingOverlay overlay,
								 CallbackInfoReturnable<BlockEntityRenderState> cir) {
		if (BlockEntityCuller.shouldSkip(blockEntity)) {
			cir.setReturnValue(null);
		}
	}
}
