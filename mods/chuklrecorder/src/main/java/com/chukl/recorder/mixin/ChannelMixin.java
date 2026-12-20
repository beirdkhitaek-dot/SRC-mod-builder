package com.chukl.recorder.mixin;

import com.chukl.recorder.audio.AudioMixer;
import com.chukl.recorder.audio.AudioTap;
import com.chukl.recorder.audio.ChannelState;
import com.chukl.recorder.audio.ChuklChannel;
import com.chukl.recorder.audio.PcmHolder;
import com.chukl.recorder.config.RecorderConfig;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirrors every game sound channel so the recorder can mix what the player hears. All hooks are optional (require = 0). */
@Mixin(Channel.class)
public abstract class ChannelMixin implements ChuklChannel {
    @Unique private ChannelState chukl$st;

    @Override
    public ChannelState chukl$state() {
        if (chukl$st == null) chukl$st = new ChannelState();
        return chukl$st;
    }

    @Inject(method = "play", at = @At("HEAD"), require = 0)
    private void chukl$play(CallbackInfo ci) { AudioMixer.onPlay(chukl$state()); }

    @Inject(method = "pause", at = @At("HEAD"), require = 0)
    private void chukl$pause(CallbackInfo ci) { AudioMixer.onPause(chukl$state()); }

    @Inject(method = "unpause", at = @At("HEAD"), require = 0)
    private void chukl$unpause(CallbackInfo ci) { AudioMixer.onUnpause(chukl$state()); }

    @Inject(method = "stop", at = @At("HEAD"), require = 0)
    private void chukl$stop(CallbackInfo ci) { AudioMixer.onStop(chukl$state()); }

    @Inject(method = "destroy", at = @At("HEAD"), require = 0)
    private void chukl$destroy(CallbackInfo ci) { AudioMixer.onStop(chukl$state()); }

    @Inject(method = "setPitch", at = @At("HEAD"), require = 0)
    private void chukl$pitch(float pitch, CallbackInfo ci) { chukl$state().setPitch(pitch); }

    @Inject(method = "setVolume", at = @At("HEAD"), require = 0)
    private void chukl$volume(float volume, CallbackInfo ci) { chukl$state().setVolume(volume); }

    @Inject(method = "setLooping", at = @At("HEAD"), require = 0)
    private void chukl$looping(boolean looping, CallbackInfo ci) { chukl$state().setLooping(looping); }

    @Inject(method = "setRelative", at = @At("HEAD"), require = 0)
    private void chukl$relative(boolean relative, CallbackInfo ci) { chukl$state().setRelative(relative); }

    @Inject(method = "setSelfPosition", at = @At("HEAD"), require = 0)
    private void chukl$pos(Vec3 pos, CallbackInfo ci) { chukl$state().setPosition(pos.x, pos.y, pos.z); }

    @Inject(method = "linearAttenuation", at = @At("HEAD"), require = 0)
    private void chukl$atten(float maxDistance, CallbackInfo ci) { chukl$state().setAttenuation(true, maxDistance); }

    @Inject(method = "disableAttenuation", at = @At("HEAD"), require = 0)
    private void chukl$noAtten(CallbackInfo ci) { chukl$state().setAttenuation(false, 0f); }

    // TAIL: by then the game has uploaded the sound, and our SoundBuffer hook has kept a reference to it.
    @Inject(method = "attachStaticBuffer", at = @At("TAIL"), require = 0)
    private void chukl$static(SoundBuffer buffer, CallbackInfo ci) {
        if (!RecorderConfig.get().recordSound) return;
        PcmHolder h = (PcmHolder) (Object) buffer;
        if (h.chukl$pcm() != null) chukl$state().attachStatic(h.chukl$pcm(), h.chukl$channels(), h.chukl$rate());
    }

    @ModifyVariable(method = "attachBufferStream", at = @At("HEAD"), argsOnly = true, require = 0)
    private AudioStream chukl$stream(AudioStream stream) {
        if (!RecorderConfig.get().recordSound) return stream;
        ChannelState st = chukl$state();
        st.attachStream(stream.getFormat().getChannels(), stream.getFormat().getSampleRate());
        return new AudioTap(stream, st);
    }
}
