package dev.turbocraft.mixin;

import dev.turbocraft.profiler.Profiler;
import net.minecraft.client.particle.ParticleGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Profiler only: times each particle group's tick. Does nothing while the overlay is off. */
@Mixin(ParticleGroup.class)
public abstract class ParticleGroupProfilerMixin {
	@Inject(method = "tickParticles", at = @At("HEAD"))
	private void turbocraft$begin(CallbackInfo ci) {
		if (Profiler.overlayOn()) {
			Profiler.particleGroupBegin();
		}
	}

	@Inject(method = "tickParticles", at = @At("RETURN"))
	private void turbocraft$end(CallbackInfo ci) {
		if (Profiler.overlayOn()) {
			Profiler.particleGroupEnd(((ParticleGroup<?>) (Object) this).getAll());
		}
	}
}
