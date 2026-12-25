package dev.activityv4.mixin;

import dev.activityv4.render.ScreenProjector;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={GameRenderer.class})
public abstract class SkyProjectionMixin {
    @Inject(method={"getBasicProjectionMatrix"}, at={@At(value="RETURN")})
    private void activityv4$projection(float fieldOfView, CallbackInfoReturnable<Matrix4f> callbackInfo) {
        Matrix4f projectionMatrix = callbackInfo.getReturnValue();
        ScreenProjector.captureProjection(callbackInfo.getReturnValue());
    }
}
