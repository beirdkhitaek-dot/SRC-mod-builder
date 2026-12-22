package dev.androidcompat.mixin;

import dev.androidcompat.NovaAndroidCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.RunArgs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void onClientInit(RunArgs args, CallbackInfo ci) {
        if (!NovaAndroidCompat.isMobile()) return;

        NovaAndroidCompat.LOGGER.info("MinecraftClient finished initializing under mobile environment.");

        try {
            MinecraftClient client = (MinecraftClient) (Object) this;

            // Force some safer defaults when possible
            if (client.options != null) {
                // These are soft suggestions – many launchers already override them
                NovaAndroidCompat.LOGGER.debug("Current view distance: {}",
                        client.options.getViewDistance().getValue());
            }
        } catch (Throwable t) {
            NovaAndroidCompat.LOGGER.warn("Post-init mobile tweak failed: {}", t.toString());
        }
    }
}
