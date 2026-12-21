package dev.gooba.addon.mixin;

import dev.gooba.addon.modules.GoobaFreeLook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class FreeLookEntityMixin {
    /** Free Look: the mouse turns the camera, not the player. */
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void gooba$turn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this != MinecraftClient.getInstance().player) return;
        GoobaFreeLook f = GoobaFreeLook.get();
        if (f != null && f.capturesMouse()) {
            f.addMouse(dx, dy);
            ci.cancel();
        }
    }
}
