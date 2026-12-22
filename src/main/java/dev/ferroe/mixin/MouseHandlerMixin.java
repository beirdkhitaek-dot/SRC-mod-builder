package dev.ferroe.mixin;

import dev.ferroe.FerroeClient;
import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.hud.HudDragController;
import dev.ferroe.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Shadow
    private double accumulatedDX;
    @Shadow
    private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void ferroeclient$aimAssist(double movementTime, CallbackInfo ci) {
        ModuleManager modules = FerroeClient.modules();
        if (modules != null && modules.aimAssist != null && modules.aimAssist.isEnabled()) {
            double[] add = modules.aimAssist.computePixels(movementTime, this.accumulatedDX, this.accumulatedDY);
            if (add != null) {
                this.accumulatedDX += add[0];
                this.accumulatedDY += add[1];
            }
        }
    }

    @Inject(method = "onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V", at = @At("HEAD"), cancellable = true)
    private void ferroeclient$onButton(long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (window != minecraft.getWindow().handle()) {
            return;
        }
        if (minecraft.screen instanceof ChatScreen && buttonInfo.button() == 0 && FerroeClient.hud() != null) {
            if (action == 1) {
                if (HudDragController.tryStartDrag(FerroeClient.hud())) {
                    ci.cancel();
                }
            } else if (action == 0 && HudDragController.isDragging()) {
                HudDragController.stopDrag();
                FerroeClient.config().save();
                ci.cancel();
            }
        }
        if (minecraft.screen instanceof ClickGuiScreen gui) {
            if (action == 1) {
                if (gui.dispatchPointerPressFromHandler(buttonInfo.button())) {
                    ci.cancel();
                }
            } else if (action == 0) {
                if (gui.dispatchPointerReleaseFromHandler(buttonInfo.button())) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "onScroll(JDD)V", at = @At("HEAD"), cancellable = true)
    private void ferroeclient$onScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (window != minecraft.getWindow().handle()) {
            return;
        }
        if (minecraft.screen instanceof ChatScreen
                && FerroeClient.hud() != null
                && HudDragController.tryResize(FerroeClient.hud(), yOffset)) {
            ci.cancel();
            return;
        }
        // Freecam: scroll changes session fly speed and blocks hotbar swapping.
        if (minecraft.screen == null) {
            ModuleManager modules = FerroeClient.modules();
            if (modules != null && modules.freecam != null && modules.freecam.isActive()) {
                modules.freecam.onScrollSpeed(yOffset);
                ci.cancel();
                return;
            }
            // Zoom: scroll adjusts factor while actively zooming.
            if (modules != null && modules.zoom != null
                    && modules.zoom.scrollAdjust.get()
                    && modules.zoom.isActivelyZooming()) {
                modules.zoom.onScrollFactor(yOffset);
                ci.cancel();
            }
        }
    }

    @ModifyExpressionValue(
            method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;sensitivity()Lnet/minecraft/client/OptionInstance;"))
    )
    private Object ferroeclient$zoomSensitivity(Object original) {
        ModuleManager modules = FerroeClient.modules();
        if (modules != null && modules.zoom != null && original instanceof Double s) {
            // While zooming: 90% of the player's current sensitivity — fully controllable, no FOV-cbrt slowdown.
            double scale = modules.zoom.lookSensitivityScale();
            if (scale >= 0.999) {
                return original;
            }
            return Math.max(0.0, s * scale);
        }
        return original;
    }
}
