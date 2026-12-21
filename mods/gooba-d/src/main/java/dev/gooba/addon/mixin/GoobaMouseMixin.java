package dev.gooba.addon.mixin;

import dev.gooba.addon.modules.GoobaFreeLook;
import dev.gooba.addon.modules.GoobaFreecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class GoobaMouseMixin {
    @Shadow private double cursorDeltaX;
    @Shadow private double cursorDeltaY;

    /** Freecam: the mouse turns the free camera. */
    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    private void gooba$freecamMouse(double timeDelta, CallbackInfo ci) {
        GoobaFreecam fc = GoobaFreecam.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (fc == null || !fc.detached() || mc.currentScreen != null) return;
        double s = mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
        double factor = s * s * s * 8.0;
        fc.turn(cursorDeltaX, cursorDeltaY, factor);
        cursorDeltaX = 0;
        cursorDeltaY = 0;
        ci.cancel();
    }

    /** Mouse wheel: Freecam speed, or Free Look zoom. */
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void gooba$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.currentScreen != null || window != mc.getWindow().getHandle()) return;
        GoobaFreecam fc = GoobaFreecam.get();
        if (fc != null && fc.scroll(vertical)) { ci.cancel(); return; }
        GoobaFreeLook fl = GoobaFreeLook.get();
        if (fl != null && fl.wantsScroll()) { fl.onScroll(vertical); ci.cancel(); }
    }
}
