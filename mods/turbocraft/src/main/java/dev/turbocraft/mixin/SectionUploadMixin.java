package dev.turbocraft.mixin;

import dev.turbocraft.core.ChunkThrottle;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Queue;

/**
 * Caps finished-mesh uploads per frame. {@code uploadAllPendingUploads} drains {@code toUpload} with
 * {@code Queue.poll()} until it returns null; returning null early just leaves the rest queued for the next frame.
 */
@Mixin(SectionRenderDispatcher.class)
public abstract class SectionUploadMixin {
	@Redirect(method = "uploadAllPendingUploads",
		at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;", ordinal = 0, remap = false),
		remap = false)
	private Object turbocraft$capUploads(Queue<?> queue) {
		if (ChunkThrottle.uploadLimitReached()) {
			return null;
		}
		return queue.poll();
	}
}
