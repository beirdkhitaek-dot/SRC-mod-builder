package com.chukl.recorder.encode;

/** Where recorded frames and sound go. Video and audio come from two different threads. */
public interface Sink {
    /** Video worker thread. */
    void video(RawFrame f) throws Exception;

    /** Video worker thread: mix of two frames, t = 0 is all a, t = 1 is all b. Default: pick the closer one. */
    default void videoBlend(RawFrame a, RawFrame b, float t) throws Exception { video(t < 0.5f ? a : b); }

    /** True if this sink can make frames between recorded frames (needs the phone encoder). */
    default boolean canBlend() { return false; }

    /** Audio thread. pcm = 16-bit little-endian stereo. */
    void audio(byte[] pcm, int len, long ptsUs);

    /** Finish the file(s). Called after both threads have stopped. */
    void close();

    /** Name of the main file that was written. */
    String fileName();

    String describe();
}
