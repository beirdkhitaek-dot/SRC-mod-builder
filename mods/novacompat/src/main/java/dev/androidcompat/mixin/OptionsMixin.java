package dev.androidcompat.mixin;

import dev.androidcompat.NovaAndroidCompat;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Soft safety for options that can cause problems on low-end Android devices.
 */
@Mixin(GameOptions.class)
public class OptionsMixin {

    @Inject(method = "load", at = @At("RETURN"))
    private void afterLoadOptions(CallbackInfo ci) {
        if (!NovaAndroidCompat.isMobile()) return;

        try {
            GameOptions options = (GameOptions) (Object) this;

            // Cap render distance if it is extremely high (common cause of OOM on phones)
            int viewDist = options.getViewDistance().getValue();
            if (viewDist > 12) {
                options.getViewDistance().setValue(8);
                NovaAndroidCompat.LOGGER.info("Capped view distance from {} to 8 for mobile stability.", viewDist);
            }

            // Disable fancy graphics / clouds if they cause issues (optional soft approach)
            // We only log for now so we don't force changes the user doesn't want
            NovaAndroidCompat.LOGGER.debug("Graphics mode: {}", options.getGraphicsMode().getValue());

        } catch (Throwable t) {
            NovaAndroidCompat.LOGGER.warn("Options safety check failed: {}", t.toString());
        }
    }
}
