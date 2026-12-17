package dev.turbocraft.mixin;

import dev.turbocraft.core.EntityLod;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Entity level of detail. {@code finalizeRenderState} runs after the render state has been filled in; in
 * vanilla it only computes the shadow, so cancelling it removes the shadow work for far entities.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityLodMixin {
	@Inject(method = "finalizeRenderState", at = @At("HEAD"), cancellable = true)
	private void turbocraft$lod(Entity entity, EntityRenderState state, CallbackInfo ci) {
		if (EntityLod.apply(entity, state)) {
			ci.cancel();
		}
	}
}
