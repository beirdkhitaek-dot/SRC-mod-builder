package com.chukl.recorder.encode;

/** Where recorded frames and sound go. Video and audio come from two different threads. */
public interface Sink {
    /** Video worker thread. */
    void video(RawFrame f) throws Exception;

    /** Audio thread. pcm = 16-bit little-endian stereo. */
    void audio(byte[] pcm, int len, long ptsUs);

    /** Finish the file(s). Called after both threads have stopped. */
    void close();

    /** Name of the main file that was written. */
    String fileName();

    String describe();
}
