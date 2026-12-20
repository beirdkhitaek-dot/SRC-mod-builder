package com.chukl.recorder.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;

/**
 * Mirror of one game sound channel (one OpenAL source). The game's sound thread updates it through mixins;
 * the recorder's audio thread mixes it. No Minecraft classes in here so it can be unit tested.
 */
public final class ChannelState {
    // ---- parameters set by the game ----
    private float volume = 1f, pitch = 1f, maxDist = 16f;
    private boolean looping, relative, attenuate = true, playing;
    private double x, y, z;

    // ---- sound data ----
    private ByteBuffer pcmRef;            // static sounds: shared, never freed by the game (GC managed)
    private short[] data;                 // static sounds, converted lazily
    private int frames, srcCh = 1;
    private float srcRate = 44100f;
    private boolean isStream, streamEnded;
    private final ArrayDeque<short[]> fifo = new ArrayDeque<>();
    private short[] cur; private int curFrames;
    private double playhead;

    // ---- timing / smoothing ----
    private long playStartNs, accumNs;
    private boolean synced;
    private float lastGL, lastGR;
    private boolean ramped;

    public synchronized void setVolume(float v) { volume = v; }
    public synchronized void setPitch(float p) { pitch = p; }
    public synchronized void setLooping(boolean l) { looping = l; }
    public synchronized void setRelative(boolean r) { relative = r; }
    public synchronized void setPosition(double px, double py, double pz) { x = px; y = py; z = pz; }
    public synchronized void setAttenuation(boolean on, float max) { attenuate = on; if (on) maxDist = max; }

    /** A new static sound was attached to this channel. */
    public synchronized void attachStatic(ByteBuffer pcm, int channels, float rate) {
        reset();
        isStream = false; pcmRef = pcm; srcCh = Math.max(1, Math.min(2, channels)); srcRate = rate; data = null;
    }

    /** A streaming sound (music, jukebox) was attached. */
    public synchronized void attachStream(int channels, float rate) {
        reset();
        isStream = true; srcCh = Math.max(1, Math.min(2, channels)); srcRate = rate; streamEnded = false;
    }

    private void reset() {
        pcmRef = null; data = null; frames = 0; fifo.clear(); cur = null; curFrames = 0; playhead = 0;
        accumNs = 0; synced = false; ramped = false; streamEnded = false; playing = false;
    }

    /** Streams: PCM that the game just decoded (16-bit little endian). */
    public synchronized void feed(ByteBuffer b) {
        if (!isStream) return;
        if (b == null || !b.hasRemaining()) { streamEnded = true; return; }
        ByteBuffer d = b.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        short[] s = new short[d.remaining() / 2];
        d.asShortBuffer().get(s);
        fifo.add(s);
    }

    public synchronized void play() { playing = true; playStartNs = System.nanoTime(); }
    public synchronized void pause() { if (playing) { accumNs += System.nanoTime() - playStartNs; playing = false; } }
    public synchronized void unpause() { if (!playing) { playing = true; playStartNs = System.nanoTime(); } }
    public synchronized void stop() { playing = false; }
    public synchronized boolean isPlaying() { return playing; }

    /**
     * Adds this channel's sound for {@code n} output frames into l/r. Returns false when the channel has nothing
     * more to play. {@code ls} is the listener.
     */
    synchronized boolean mix(float[] l, float[] r, int n, float outRate, AudioMixer.Listener ls) {
        if (!playing) return false;
        if (!isStream && data == null) {
            if (pcmRef == null) return false;
            ByteBuffer d = pcmRef.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            short[] s = new short[d.remaining() / 2];
            d.asShortBuffer().get(s);
            data = s; frames = s.length / srcCh;
        }
        double step = Math.max(0.01, pitch) * srcRate / outRate;
        if (!synced) {           // sound started before mixing began: jump to where it should be by now
            synced = true;
            if (!isStream) {
                double elapsed = (accumNs + (System.nanoTime() - playStartNs)) / 1e9;
                playhead = elapsed * Math.max(0.01, pitch) * srcRate;
                if (frames == 0) return false;
                if (playhead >= frames) { if (looping) playhead %= frames; else { playing = false; return false; } }
            }
        }
        // ---- loudness and panning ----
        float gain = volume;
        double ex = relative ? x : x - ls.x, ey = relative ? y : y - ls.y, ez = relative ? z : z - ls.z;
        double dist = Math.sqrt(ex * ex + ey * ey + ez * ez);
        if (attenuate) gain *= Math.max(0f, 1f - (float) (dist / Math.max(0.001f, maxDist)));
        float gl, gr;
        if (srcCh == 1) {
            double pan = 0;      // -1 left .. +1 right
            if (!relative && dist > 1e-4) pan = -(ex * ls.lx + ey * ls.ly + ez * ls.lz) / dist;
            double ang = (pan + 1.0) * Math.PI / 4.0;
            gl = gain * (float) Math.cos(ang); gr = gain * (float) Math.sin(ang);
        } else { gl = gain; gr = gain; }
        if (!ramped) { lastGL = gl; lastGR = gr; ramped = true; }
        final float g0l = lastGL, g0r = lastGR, inv = 1f / n;
        lastGL = gl; lastGR = gr;
        final float k = 1f / 32768f;

        if (!isStream) {
            for (int i = 0; i < n; i++) {
                int i0 = (int) playhead;
                if (i0 >= frames) {
                    if (looping && frames > 0) { playhead -= frames; i0 = (int) playhead; }
                    else { playing = false; return false; }
                }
                int i1 = i0 + 1 >= frames ? (looping ? 0 : i0) : i0 + 1;
                float fr = (float) (playhead - i0);
                float sl, sr;
                if (srcCh == 1) {
                    sl = sr = (data[i0] * (1f - fr) + data[i1] * fr) * k;
                } else {
                    sl = (data[i0 * 2] * (1f - fr) + data[i1 * 2] * fr) * k;
                    sr = (data[i0 * 2 + 1] * (1f - fr) + data[i1 * 2 + 1] * fr) * k;
                }
                float t = i * inv;
                l[i] += sl * (g0l + (gl - g0l) * t);
                r[i] += sr * (g0r + (gr - g0r) * t);
                playhead += step;
            }
            return true;
        }
        // streaming
        for (int i = 0; i < n; i++) {
            if (cur == null || playhead >= curFrames) {
                if (cur != null) playhead -= curFrames;
                cur = fifo.poll();
                if (cur == null) {
                    curFrames = 0; playhead = 0;
                    if (streamEnded) { playing = false; return false; }
                    return true;     // underrun: silence until the game decodes more
                }
                curFrames = cur.length / srcCh;
                if (curFrames == 0) { cur = null; continue; }
            }
            int i0 = (int) playhead;
            int i1 = i0 + 1;
            short[] nx = cur; int j1 = i1;
            if (i1 >= curFrames) { nx = fifo.peek(); j1 = 0; if (nx == null) { nx = cur; j1 = i0; } }
            float fr = (float) (playhead - i0);
            float sl, sr;
            if (srcCh == 1) {
                sl = sr = (cur[i0] * (1f - fr) + nx[j1] * fr) * k;
            } else {
                sl = (cur[i0 * 2] * (1f - fr) + nx[j1 * 2] * fr) * k;
                sr = (cur[i0 * 2 + 1] * (1f - fr) + nx[j1 * 2 + 1] * fr) * k;
            }
            float t = i * inv;
            l[i] += sl * (g0l + (gl - g0l) * t);
            r[i] += sr * (g0r + (gr - g0r) * t);
            playhead += step;
        }
        return true;
    }
}
