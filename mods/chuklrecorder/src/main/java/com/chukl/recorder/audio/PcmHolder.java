package com.chukl.recorder.audio;

import java.nio.ByteBuffer;

/** Implemented on the game's SoundBuffer by a mixin: keeps a reference to the decoded sound. */
public interface PcmHolder {
    ByteBuffer chukl$pcm();
    int chukl$channels();
    float chukl$rate();
}
