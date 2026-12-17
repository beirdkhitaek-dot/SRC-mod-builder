package dev.turbocraft.mixin;

import dev.turbocraft.profiler.Profiler;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Profiler only: times how long each entity takes to submit its draw commands. This is CPU time spent on the
 * render thread, not GPU time. The extra parameters are declared as Object so they do not need imports.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityProfilerMixin {
	@Inject(method = "submit", at = @At("HEAD"))
	private void turbocraft$begin(EntityRenderState state, Object camera, double x, double y, double z,
								  Object poseStack, Object collector, CallbackInfo ci) {
		if (Profiler.overlayOn()) {
			Profiler.entityBegin();
		}
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void turbocraft$end(EntityRenderState state, Object camera, double x, double y, double z,
								Object poseStack, Object collector, CallbackInfo ci) {
		if (Profiler.overlayOn()) {
			Profiler.entityEnd(state.entityType);
		}
	}
}
