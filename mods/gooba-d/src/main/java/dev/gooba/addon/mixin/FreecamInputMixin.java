package dev.gooba.addon.mixin;

import dev.gooba.addon.modules.GoobaFreecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class FreecamInputMixin {
    /** Freecam: the keys fly the camera, so the body gets no walking input. */
    @Inject(method = "tick", at = @At("TAIL"))
    private void gooba$freezeBody(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        GoobaFreecam fc = GoobaFreecam.get();
        if (fc != null && fc.detached() && mc.player != null && mc.player.input == (Object) this) {
            InputAccessor acc = (InputAccessor) this;
            acc.gooba$setPlayerInput(PlayerInput.DEFAULT);
            acc.gooba$setMovementVector(Vec2f.ZERO);
        }
    }
}
