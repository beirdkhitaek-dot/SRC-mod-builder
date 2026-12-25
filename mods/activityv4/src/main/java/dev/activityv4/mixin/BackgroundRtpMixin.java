package dev.activityv4.mixin;

import dev.activityv4.ExplorationInit;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value={GameRenderer.class})
abstract class BackgroundRtpMixin {
    BackgroundRtpMixin() {
    }

    @Redirect(method={"render"}, at=@At(value="FIELD", target="Lnet/minecraft/client/option/GameOptions;pauseOnLostFocus:Z"), require=1)
    private boolean bypassPauseOnFocusLoss(GameOptions gameOptions) {
        return gameOptions.pauseOnLostFocus && !ExplorationInit.backgroundRtp();
    }
}
