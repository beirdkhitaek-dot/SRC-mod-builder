package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ferroe.module.modules.misc.FreecamModule;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public class GuiCrosshairMixin {
    /** Freecam uses third-person for the body — still show the crosshair for ESP aiming. */
    @ModifyExpressionValue(
        method = "renderCrosshair",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z")
    )
    private boolean ferroeclient$freecamKeepCrosshair(boolean firstPerson) {
        FreecamModule freecam = FreecamModule.get();
        if (freecam != null && freecam.isActive()) {
            return true;
        }
        return firstPerson;
    }
}
