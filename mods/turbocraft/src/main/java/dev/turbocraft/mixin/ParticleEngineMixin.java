package dev.turbocraft.mixin;

import dev.turbocraft.core.ParticleBudget;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void turbocraft$resetBudget(CallbackInfo ci) {
		ParticleBudget.resetTick();
	}

	@Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
	private void turbocraft$limit(Particle particle, CallbackInfo ci) {
		if (!ParticleBudget.tryConsume()) {
			ci.cancel();
		}
	}
}
