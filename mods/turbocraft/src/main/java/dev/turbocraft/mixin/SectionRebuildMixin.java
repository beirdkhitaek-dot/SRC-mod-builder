package dev.turbocraft.mixin;

import dev.turbocraft.core.ChunkThrottle;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chunk rebuild throttle. Vanilla calls {@code rebuildSectionAsync(cache)} and then {@code setNotDirty()} on
 * the same section. To postpone a rebuild safely both must be cancelled together, otherwise the section would
 * be marked clean and never rebuilt (invisible block changes). {@link ChunkThrottle} remembers which section
 * it postponed so that only that section's next {@code setNotDirty()} is skipped.
 */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class SectionRebuildMixin {
	@Inject(method = "rebuildSectionAsync", at = @At("HEAD"), cancellable = true)
	private void turbocraft$deferRebuild(RenderRegionCache cache, CallbackInfo ci) {
		if (ChunkThrottle.deferRebuild(this)) {
			ci.cancel();
		}
	}

	@Inject(method = "setNotDirty", at = @At("HEAD"), cancellable = true)
	private void turbocraft$keepDirty(CallbackInfo ci) {
		if (ChunkThrottle.keepDirty(this)) {
			ci.cancel();
		}
	}
}
