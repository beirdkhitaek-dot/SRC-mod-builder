package dev.turbocraft.mixin;

import dev.turbocraft.core.TurboRuntime;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the frame-time tuner, profiler and per-frame counters. Without this mixin the tuner has no data. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void turbocraft$onFrame(boolean renderLevel, CallbackInfo ci) {
		TurboRuntime.onFrame();
	}
}
