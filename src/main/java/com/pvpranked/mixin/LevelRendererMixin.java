package com.pvpranked.mixin;

import com.pvpranked.FaithfulMace;
import com.pvpranked.client.MaceClientUtil;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow private ClientLevel level;

    @Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
    private void faithfulmace$smash(int event, BlockPos pos, int data, CallbackInfo ci) {
        if (event == FaithfulMace.MACE_SMASH_WORLD_EVENT_ID && this.level != null) {
            MaceClientUtil.spawnSmashAttackParticles(this.level, pos, data);
            ci.cancel();
        }
    }
}
