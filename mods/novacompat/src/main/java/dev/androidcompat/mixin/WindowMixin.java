package dev.androidcompat.mixin;

import dev.androidcompat.NovaAndroidCompat;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents several common window-related crashes on Android / GL4ES.
 */
@Mixin(Window.class)
public class WindowMixin {

    @Inject(method = "setIcon", at = @At("HEAD"), cancellable = true)
    private void cancelSetIcon(CallbackInfo ci) {
        if (NovaAndroidCompat.isMobile()) {
            // Icon loading often fails or is unnecessary on mobile
            ci.cancel();
        }
    }
}
