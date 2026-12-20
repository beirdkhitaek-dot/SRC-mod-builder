package com.chukl.recorder.audio;

import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Wraps a music/jukebox stream: copies each decoded chunk to the recorder and passes it on untouched. */
public final class AudioTap implements AudioStream {
    private final AudioStream in;
    private final ChannelState state;

    public AudioTap(AudioStream in, ChannelState state) { this.in = in; this.state = state; }

    @Override public AudioFormat getFormat() { return in.getFormat(); }

    @Override public ByteBuffer read(int size) throws IOException {
        ByteBuffer b = in.read(size);
        if (AudioMixer.capturing) state.feed(b);
        return b;
    }

    @Override public void close() throws IOException { in.close(); }
}
