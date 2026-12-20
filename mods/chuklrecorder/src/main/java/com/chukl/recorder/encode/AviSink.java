package com.chukl.recorder.encode;

import java.io.File;
import java.io.IOException;

/**
 * Fallback path (any device): MJPEG AVI written by pure Java, sound saved next to it as a .wav.
 * If ffmpeg happens to exist, it is merged into an MP4 at the end.
 */
public final class AviSink implements Sink {
    private static final long SPLIT_BYTES = 1_500_000_000L;

    private final File dir, avi0;
    private final String stamp;
    private final int outW, outH, fps, jpegQ;
    private final boolean swap, mp4After;
    private final long startNanos;
    private final JpegEncoder enc = new JpegEncoder();
    private final int[] rgb;
    private AviWriter av;
    private File current;
    private int part = 1;
    private long segStart;
    private WavWriter wav;
    private File wavFile;
    private String finalName;

    public AviSink(File dir, String stamp, int outW, int outH, int fps, int jpegQ, boolean swap, boolean mp4After,
                   long startNanos, int audioRate, int audioChannels) throws IOException {
        this.dir = dir; this.stamp = stamp; this.outW = outW; this.outH = outH; this.fps = fps; this.jpegQ = jpegQ;
        this.swap = swap; this.mp4After = mp4After; this.startNanos = startNanos; this.segStart = startNanos;
        this.rgb = new int[outW * outH];
        dir.mkdirs();
        current = new File(dir, "Recording_" + stamp + ".avi");
        avi0 = current;
        av = new AviWriter(current, outW, outH, fps);
        finalName = current.getName();
        if (audioChannels > 0) { wavFile = new File(dir, "Recording_" + stamp + ".wav"); wav = new WavWriter(wavFile, audioRate, audioChannels); }
    }

    @Override public void video(RawFrame f) throws Exception {
        toRgb(f, rgb);
        long idx = Math.round((f.nanos - segStart) * (double) fps / 1e9);
        while (av.frames() < idx - 1) av.repeatFrame();   // game lagged: keep correct playback speed
        av.writeFrame(enc.encode(rgb, outW, outH, jpegQ));
        if (av.bytes() > SPLIT_BYTES) {
            av.close();
            convert(current, null);
            part++;
            current = new File(dir, "Recording_" + stamp + "_part" + part + ".avi");
            av = new AviWriter(current, outW, outH, fps);
            finalName = current.getName();
            segStart = System.nanoTime();
        }
    }

    @Override public void audio(byte[] pcm, int len, long ptsUs) { if (wav != null) wav.write(pcm, len); }

    @Override public void close() {
        try { av.close(); } catch (IOException ignored) { }
        if (wav != null) wav.close();
        String conv = convert(current, wavFile);
        if (conv != null) finalName = conv;
    }

    @Override public String fileName() { return finalName; }
    @Override public String describe() { return "AVI " + outW + "x" + outH + (wav != null ? " + separate .wav sound" : ""); }

    /** GPU pixels (0xAABBGGRR, bottom-up rows) -> 0xRRGGBB, flipped and downscaled with a 2x2 average. */
    private void toRgb(RawFrame f, int[] out) {
        final int sw = f.w, sh = f.h;
        final int[] src = f.raw;
        final boolean same = sw == outW && sh == outH;
        for (int y = 0; y < outH; y++) {
            int sy0 = same ? y : (int) ((long) y * sh / outH);
            int sy1 = Math.min(sh - 1, sy0 + 1);
            int r0 = (sh - 1 - sy0) * sw, r1 = (sh - 1 - sy1) * sw;
            int o = y * outW;
            for (int x = 0; x < outW; x++) {
                int r, g, b;
                if (same) {
                    int p = src[r0 + x];
                    r = p & 255; g = (p >> 8) & 255; b = (p >> 16) & 255;
                } else {
                    int sx0 = (int) ((long) x * sw / outW), sx1 = Math.min(sw - 1, sx0 + 1);
                    int a = src[r0 + sx0], c = src[r0 + sx1], d = src[r1 + sx0], e = src[r1 + sx1];
                    r = ((a & 255) + (c & 255) + (d & 255) + (e & 255)) >> 2;
                    g = (((a >> 8) & 255) + ((c >> 8) & 255) + ((d >> 8) & 255) + ((e >> 8) & 255)) >> 2;
                    b = (((a >> 16) & 255) + ((c >> 16) & 255) + ((d >> 16) & 255) + ((e >> 16) & 255)) >> 2;
                }
                out[o + x] = swap ? ((b << 16) | (g << 8) | r) : ((r << 16) | (g << 8) | b);
            }
        }
    }

    private String convert(File avi, File wavIn) {
        if (!mp4After || !avi.exists()) return null;
        try {
            File out = new File(avi.getParentFile(), avi.getName().replace(".avi", ".mp4"));
            java.util.List<String> cmd = new java.util.ArrayList<>(java.util.List.of("ffmpeg", "-y", "-v", "error", "-i", avi.getAbsolutePath()));
            boolean withAudio = wavIn != null && wavIn.exists() && avi == current;
            if (withAudio) { cmd.add("-i"); cmd.add(wavIn.getAbsolutePath()); }
            cmd.addAll(java.util.List.of("-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p"));
            if (withAudio) cmd.addAll(java.util.List.of("-c:a", "aac", "-b:a", "128k", "-shortest"));
            cmd.addAll(java.util.List.of("-movflags", "+faststart", out.getAbsolutePath()));
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            if (p.waitFor() == 0 && out.length() > 0) { avi.delete(); if (withAudio) wavIn.delete(); return out.getName(); }
            out.delete();
        } catch (Throwable ignored) { /* no ffmpeg: keep the AVI */ }
        return null;
    }
}
