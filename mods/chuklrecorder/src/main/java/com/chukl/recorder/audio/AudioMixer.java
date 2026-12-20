package com.chukl.recorder.audio;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Mixes every playing game sound into one stereo 16-bit stream, on the recorder's own thread. */
public final class AudioMixer {
    public static final class Listener { public volatile double x, y, z; public volatile float lx = 1f, ly, lz; }

    private static final Set<ChannelState> ACTIVE = ConcurrentHashMap.newKeySet();
    public static final Listener LISTENER = new Listener();
    /** True while a recording wants sound: streams only copy their data then. */
    public static volatile boolean capturing;

    // ---- called from the game's sound hooks ----
    public static void onPlay(ChannelState s) {
        s.play();
        if (ACTIVE.size() > 256) ACTIVE.removeIf(c -> !c.isPlaying());
        ACTIVE.add(s);
    }
    public static void onPause(ChannelState s) { s.pause(); }
    public static void onUnpause(ChannelState s) { s.unpause(); ACTIVE.add(s); }
    public static void onStop(ChannelState s) { s.stop(); ACTIVE.remove(s); }

    public static void setListener(double x, double y, double z, float lx, float ly, float lz) {
        LISTENER.x = x; LISTENER.y = y; LISTENER.z = z; LISTENER.lx = lx; LISTENER.ly = ly; LISTENER.lz = lz;
    }

    // ---- recorder side ----
    private final float rate;
    private final float[] l = new float[4096], r = new float[4096];

    public AudioMixer(int sampleRate) { this.rate = sampleRate; }

    /** Writes {@code frames} stereo frames (16-bit little endian) into out. frames must be <= 4096. */
    public int mixInto(byte[] out, int frames) {
        java.util.Arrays.fill(l, 0, frames, 0f);
        java.util.Arrays.fill(r, 0, frames, 0f);
        for (ChannelState s : ACTIVE) {
            if (!s.mix(l, r, frames, rate, LISTENER)) { if (!s.isPlaying()) ACTIVE.remove(s); }
        }
        int o = 0;
        for (int i = 0; i < frames; i++) {
            int a = clip(l[i]), b = clip(r[i]);
            out[o++] = (byte) a; out[o++] = (byte) (a >> 8);
            out[o++] = (byte) b; out[o++] = (byte) (b >> 8);
        }
        return o;
    }

    private static int clip(float v) {
        int s = Math.round(v * 32767f);
        return s > 32767 ? 32767 : Math.max(s, -32768);
    }
}
