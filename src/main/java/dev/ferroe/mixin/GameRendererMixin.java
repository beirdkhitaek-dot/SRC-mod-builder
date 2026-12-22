package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.misc.FreecamModule;
import dev.ferroe.render.BlurHook;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.WorldProjection;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    /**
     * Single overlay hook at the end of {@code GameRenderer.render} — after vanilla GUI,
     * deferred frame graph, and hotbar flush. Earlier hooks (e.g. after incrementFrameNumber)
     * draw before the GUI pass and get painted over.
     */
    @Inject(
        method = "render(Lnet/minecraft/client/DeltaTracker;Z)V",
        at = @At("TAIL")
    )
    private void ferroeclient$renderOverlay(DeltaTracker deltaTracker, boolean bl, CallbackInfo ci) {
        OverlayRenderer.render();
    }

    @Inject(
        method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setProjectionMatrix(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/ProjectionType;)V"
        )
    )
    private void ferroeclient$captureProjection(DeltaTracker deltaTracker, CallbackInfo ci,
                                                @Local(ordinal = 0) Matrix4f projection) {
        WorldProjection.capture(projection, deltaTracker.getGameTimeDeltaPartialTick(false));
    }

    @ModifyArg(
        method = "render(Lnet/minecraft/client/DeltaTracker;Z)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/client/Camera;Z)V"
        ),
        index = 5
    )
    private int ferroeclient$overrideBlurRadius(int blurriness) {
        return BlurHook.apply(blurriness);
    }

    @ModifyReturnValue(
        method = "getFov(Lnet/minecraft/client/Camera;FZ)F",
        at = @At("RETURN")
    )
    private float ferroeclient$zoomFov(float original) {
        ModuleManager modules = FerroeClient.modules();
        if (modules != null && modules.zoom != null) {
            double factor = modules.zoom.currentFactor();
            return factor > 1.0001 ? (float) (original / factor) : original;
        }
        return original;
    }

    @ModifyExpressionValue(
        method = "renderItemInHand",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z")
    )
    private boolean ferroeclient$freecamHands(boolean isFirstPerson) {
        FreecamModule freecam = FreecamModule.get();
        if (freecam != null && freecam.isActive() && freecam.renderHands()) {
            return true;
        }
        return isFirstPerson;
    }
}
