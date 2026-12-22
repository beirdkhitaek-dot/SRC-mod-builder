package dev.ferroe.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
   @Invoker("getProjectionMatrixForCulling")
   Matrix4f ferroe$getProjectionMatrixForCulling(float partialTick);
}
