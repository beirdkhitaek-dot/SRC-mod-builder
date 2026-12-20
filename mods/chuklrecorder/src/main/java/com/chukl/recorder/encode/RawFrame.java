package com.chukl.recorder.encode;

/** One captured game frame: raw GPU pixels (R,G,B,A bytes as little-endian ints, rows bottom-up). */
public final class RawFrame {
    public int[] raw;
    public int w, h;
    public long nanos;
}
