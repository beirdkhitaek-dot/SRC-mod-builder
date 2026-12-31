package com.jfant.specter.mixin;

import com.jfant.specter.modules.Reach;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the Reach module's extra range to the player's interaction ranges. Uses a plain vanilla {@code @Inject} at RETURN
 * rather than MixinExtras' {@code @ModifyReturnValue}, which is not on this build's compile classpath.
 */
@Mixin(Player.class)
public class PlayerReachMixin {

    @Inject(method = "entityInteractionRange", at = @At("RETURN"), cancellable = true)
    private void specter$entityReach(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(cir.getReturnValue() + Reach.entityExtra());
    }

    @Inject(method = "blockInteractionRange", at = @At("RETURN"), cancellable = true)
    private void specter$blockReach(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(cir.getReturnValue() + Reach.blockExtra());
    }
}
