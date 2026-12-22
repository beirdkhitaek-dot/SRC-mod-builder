package dev.ferroe.mixin;

import dev.ferroe.render.OverlayRenderer;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs the client's below-vanilla overlay pass, from the head of
 * {@code Gui.render} — before the hotbar, and before any open screen.
 * <p>
 * The rest of the overlay draws at the tail of {@code GameRenderer.render}, after
 * the entire GUI pass, which is what keeps the module list and region map
 * readable on top during play. Two things need the other side of that pass:
 * tracers, which otherwise lie straight across the hotbar, and the HUD itself
 * once a screen is open, so it sits behind the pause blur the way the chunk
 * overlays do rather than floating over the buttons.
 * <p>
 * {@code Gui.render} still runs with a screen up, which is what makes this the
 * right hook for both.
 */
@Mixin(Gui.class)
public class GuiTracerMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void ferroeclient$fallbackHud(net.minecraft.client.gui.GuiGraphics gg, net.minecraft.client.DeltaTracker dt, CallbackInfo ci) {
        try {
            OverlayRenderer.renderFallbackHud(gg);
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void ferroeclient$renderTracersBelowHud(CallbackInfo ci) {
        OverlayRenderer.renderBelowScreen();
    }
}
