package com.chukl.farmfix.mixin;

import com.chukl.farmfix.FarmFix;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
    /** Redstone farms play thousands of piston/hopper/dropper sounds. */
    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
            at = @At("HEAD"), cancellable = true)
    private void farmfix$sounds(Entity except, double x, double y, double z, Holder<SoundEvent> sound, SoundSource source,
                                float volume, float pitch, long seed, CallbackInfo ci) {
        if (FarmFix.dropSound(x, y, z)) ci.cancel();
    }

    /** Far items / TNT / XP orbs are not drawn, so their client-side movement and collisions are skipped too. */
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void farmfix$skipFar(Entity entity, CallbackInfo ci) {
        if (FarmFix.skipTick(entity)) ci.cancel();
    }
}
