package com.chukl.recorder.mixin;

import com.chukl.recorder.audio.AudioMixer;
import net.minecraft.client.Camera;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    // The game calls this every tick with the camera it uses as the listener: we need it to place sounds left/right.
    @Inject(method = "updateSource", at = @At("HEAD"), require = 0)
    private void chukl$listener(Camera camera, CallbackInfo ci) {
        Vec3 p = camera.position();
        Vector3fc left = camera.leftVector();
        AudioMixer.setListener(p.x, p.y, p.z, left.x(), left.y(), left.z());
    }
}
