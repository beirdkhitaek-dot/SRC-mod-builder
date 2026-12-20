package com.chukl.farmfix.mixin;

import com.chukl.farmfix.FarmFix;
import com.chukl.farmfix.config.FarmConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.ThreadLocalRandom;

@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    /** TNT blasts and farm effects spawn huge clouds of particles. Drop far ones and thin out the rest. */
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void farmfix$thin(ParticleOptions options, double x, double y, double z, double vx, double vy, double vz,
                              CallbackInfoReturnable<Particle> cir) {
        if (!FarmFix.active) return;
        FarmConfig c = FarmConfig.get();
        if (!c.thinParticles) return;
        Entity cam = Minecraft.getInstance().getCameraEntity();
        if (cam == null) return;
        double dx = x - cam.getX(), dy = y - cam.getY(), dz = z - cam.getZ();
        double d2 = dx * dx + dy * dy + dz * dz;
        double r = c.strength.entityRange * 0.75;
        boolean drop = d2 > r * r;
        if (!drop && d2 > 25.0) drop = ThreadLocalRandom.current().nextInt(100) >= c.strength.particleKeepPercent;
        if (drop) { FarmFix.particlesDropped++; cir.setReturnValue(null); }
    }
}
