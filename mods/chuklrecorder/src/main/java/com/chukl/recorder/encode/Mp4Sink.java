package com.chukl.recorder.encode;

import java.io.File;
import java.io.IOException;

/** Hardware path: H.264 video + AAC sound written to a normal MP4 by the phone's own encoders. */
public final class Mp4Sink implements Sink {
    private final long handle;
    private final File file;
    private final boolean swap;
    private final String info;

    private Mp4Sink(long handle, File file, boolean swap, String info) { this.handle = handle; this.file = file; this.swap = swap; this.info = info; }

    public static Mp4Sink open(File file, int w, int h, int fps, int bitrate, int sampleRate, int channels, long startNanos, boolean swap) throws IOException {
        file.getParentFile().mkdirs();
        long hd = NativeEnc.start(file.getAbsolutePath(), w, h, fps, bitrate, sampleRate, channels, startNanos / 1000L);
        if (hd == 0L) { file.delete(); throw new IOException(NativeEnc.error()); }
        return new Mp4Sink(hd, file, swap, "hardware MP4 " + w + "x" + h + ", " + (bitrate / 1000) + " kbps" + (channels > 0 ? " + sound" : ""));
    }

    @Override public void video(RawFrame f) throws Exception {
        if (!NativeEnc.video(handle, f.raw, f.w, f.h, swap)) throw new IOException(NativeEnc.error());
    }

    @Override public boolean canBlend() { return true; }

    @Override public void videoBlend(RawFrame a, RawFrame bb, float t) throws Exception {
        int q = Math.max(0, Math.min(256, Math.round(t * 256f)));
        if (q == 0) { video(a); return; }
        if (q == 256) { video(bb); return; }
        if (a.w != bb.w || a.h != bb.h) { video(t < 0.5f ? a : bb); return; }
        if (!NativeEnc.videoBlend(handle, a.raw, bb.raw, a.w, a.h, swap, q)) throw new IOException(NativeEnc.error());
    }

    @Override public void audio(byte[] pcm, int len, long ptsUs) { NativeEnc.audio(handle, pcm, len, ptsUs); }
    @Override public void close() { NativeEnc.stop(handle); }
    @Override public String fileName() { return file.getName(); }
    @Override public String describe() { return info; }
}
