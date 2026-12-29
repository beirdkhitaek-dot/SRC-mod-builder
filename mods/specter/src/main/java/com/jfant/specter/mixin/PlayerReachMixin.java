package com.jfant.specter.mixin;

import com.jfant.specter.modules.Reach;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyReturnValue;

@Mixin(Player.class)
public class PlayerReachMixin {

    @ModifyReturnValue(method = "entityInteractionRange", at = @At("RETURN"))
    private double specter$entityReach(double original) {
        return original + Reach.entityExtra();
    }

    @ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
    private double specter$blockReach(double original) {
        return original + Reach.blockExtra();
    }
}
