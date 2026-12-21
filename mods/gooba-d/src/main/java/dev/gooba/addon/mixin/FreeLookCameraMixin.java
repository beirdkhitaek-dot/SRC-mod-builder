package dev.gooba.addon.mixin;

import dev.gooba.addon.modules.GoobaFreeLook;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Camera.class)
public class FreeLookCameraMixin {
    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"))
    private void gooba$rotation(Args args) {
        GoobaFreeLook f = GoobaFreeLook.get();
        if (f != null && f.looking()) {
            args.set(0, f.camYaw());
            args.set(1, f.camPitch());
        }
    }

    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void gooba$noClip(float distance, CallbackInfoReturnable<Float> cir) {
        GoobaFreeLook f = GoobaFreeLook.get();
        if (f != null && f.wallsIgnored()) cir.setReturnValue(distance);
    }
}
