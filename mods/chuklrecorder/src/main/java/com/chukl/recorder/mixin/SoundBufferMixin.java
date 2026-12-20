package com.chukl.recorder.mixin;

import com.chukl.recorder.audio.PcmHolder;
import com.chukl.recorder.config.RecorderConfig;
import com.mojang.blaze3d.audio.SoundBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.util.OptionalInt;

@Mixin(SoundBuffer.class)
public abstract class SoundBufferMixin implements PcmHolder {
    @Shadow private ByteBuffer data;
    @Shadow @org.spongepowered.asm.mixin.Final private AudioFormat format;

    @Unique private ByteBuffer chukl$pcm;

    // The game drops its copy of the sound right after uploading it; keep a reference first (it is never freed manually).
    @Inject(method = "getAlBuffer", at = @At("HEAD"), require = 0)
    private void chukl$keep(CallbackInfoReturnable<OptionalInt> cir) {
        if (chukl$pcm == null && data != null && RecorderConfig.get().recordSound) chukl$pcm = data.duplicate();
    }

    @Override public ByteBuffer chukl$pcm() { return chukl$pcm; }
    @Override public int chukl$channels() { return format.getChannels(); }
    @Override public float chukl$rate() { return format.getSampleRate(); }
}
