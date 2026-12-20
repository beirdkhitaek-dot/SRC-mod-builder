package com.chukl.recorder;

import com.chukl.recorder.audio.AudioMixer;
import com.chukl.recorder.config.RecorderConfig;
import com.chukl.recorder.encode.AviSink;
import com.chukl.recorder.encode.Mp4Sink;
import com.chukl.recorder.encode.NativeEnc;
import com.chukl.recorder.encode.RawFrame;
import com.chukl.recorder.encode.Sink;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Records the finished game frame (world + HUD + menus) plus the game's sound into recordings/ in the instance folder.
 *
 * Why it should not lag the game:
 *  - the render thread only issues one GPU copy and one straight memory copy per captured frame
 *  - everything else (resize, H.264/AAC encoding, MP4 writing) runs on other threads, kept off the fast CPU cores
 *  - on Android the phone's hardware encoder does the video work (no JPEG, no CPU encoding)
 *  - "Smooth game first" lowers the recording rate by itself when capturing costs the game too much
 */
public final class Recorder {
    private static final int RATE = 44100;

    private static volatile boolean recording, capturePending, sinkReady, audioRun;
    private static volatile long startNanos, readyNanos, nextCaptureNanos;
    private static volatile long costEmaNs = 2_000_000L;
    private static volatile long rendered, captured;
    private static volatile int dropped;
    private static volatile String lastFile = "";

    private static ArrayBlockingQueue<RawFrame> queue, pool;
    private static Thread vWorker, aWorker;
    private static volatile Sink sink;
    private static int outW, outH, outFps, capFps, jpegQ, bitrate;
    private static boolean wantOut, interp;
    private static long latencyNs;
    private static boolean smooth, swapColors, soundOn, useMp4, mp4After, toMovies;
    private static GpuBuffer readback;

    public static boolean isRecording() { return recording; }
    public static long elapsedSeconds() { return recording ? (System.nanoTime() - startNanos) / 1_000_000_000L : 0; }
    public static File recordingsDir() { return new File(FabricLoader.getInstance().getGameDir().toFile(), "recordings"); }

    public static void toggle() { if (recording) stop(); else start(); }

    public static synchronized void start() {
        if (recording || vWorker != null && vWorker.isAlive()) return;
        Minecraft mc = Minecraft.getInstance();
        RecorderConfig cfg = RecorderConfig.get();
        GpuTexture tex = mc.getMainRenderTarget().getColorTexture();
        if (tex == null || tex.getFormat().pixelSize() != 4) { say("Cannot record on this graphics setup"); return; }
        int fw = tex.getWidth(0), fh = tex.getHeight(0);
        outW = Math.max(16, ((int) (fw * cfg.size.scale)) & ~1);
        outH = Math.max(16, ((int) (fh * cfg.size.scale)) & ~1);
        capFps = cfg.fps;
        wantOut = cfg.outputFps > cfg.fps;
        outFps = wantOut ? cfg.outputFps : cfg.fps;
        interp = false;
        latencyNs = 2_000_000_000L / capFps + 30_000_000L;
        smooth = cfg.smoothGameplay; swapColors = cfg.swapRedBlue; soundOn = cfg.recordSound;
        useMp4 = cfg.useMp4; mp4After = cfg.convertToMp4; toMovies = cfg.copyToMovies; jpegQ = cfg.quality.jpeg;
        double bpp = switch (cfg.quality) { case LOW -> 0.08; case GOOD -> 0.14; case HIGH -> 0.22; default -> 0.35; };
        bitrate = (int) Math.max(4_000_000, Math.min(40_000_000, outW * (double) outH * Math.min(outFps, capFps * 1.5) * bpp));
        queue = new ArrayBlockingQueue<>(2);
        pool = new ArrayBlockingQueue<>(5);
        for (int i = 0; i < 5; i++) { RawFrame f = new RawFrame(); f.raw = new int[fw * fh]; pool.add(f); }
        dropped = 0; rendered = 0; captured = 0; capturePending = false; costEmaNs = 2_000_000L; sinkReady = false;
        startNanos = System.nanoTime(); nextCaptureNanos = startNanos;
        recording = true;
        AudioMixer.capturing = soundOn;
        vWorker = new Thread(Recorder::videoMain, "ChuklRecorder-Video");
        vWorker.start();
    }

    public static synchronized void stop() {
        if (!recording && vWorker == null) return;
        recording = false;
        Thread t = vWorker;
        try { if (t != null) t.join(40000); } catch (InterruptedException ignored) { }
    }

    // ---------------------------------------------------------------- render thread

    /** Called once per rendered frame, after the whole frame is drawn. */
    public static void onFrameRendered() {
        if (!recording || !sinkReady) return;
        rendered++;
        if (capturePending) return;
        long now = System.nanoTime();
        if (now < nextCaptureNanos) return;
        RawFrame fr = pool.poll();
        if (fr == null) { dropped++; return; }
        try {
            Minecraft mc = Minecraft.getInstance();
            RenderTarget rt = mc.getMainRenderTarget();
            GpuTexture tex = rt.getColorTexture();
            if (tex == null) { pool.offer(fr); return; }
            final int w = tex.getWidth(0), h = tex.getHeight(0);
            final int n = w * h;
            long size = (long) n * 4L;
            GpuDevice dev = RenderSystem.getDevice();
            if (readback == null || readback.isClosed() || readback.size() != size) {
                if (readback != null && !readback.isClosed()) readback.close();
                readback = dev.createBuffer(() -> "ChuklRecorder readback", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, size);
            }
            if (fr.raw.length < n) fr.raw = new int[n];
            final GpuBuffer buf = readback;
            final CommandEncoder enc = dev.createCommandEncoder();
            capturePending = true;
            enc.copyTextureToBuffer(tex, buf, 0L, () -> {
                long c0 = System.nanoTime();
                try (GpuBuffer.MappedView mv = enc.mapBuffer(buf, true, false)) {
                    IntBuffer ib = mv.data().duplicate().order(ByteOrder.nativeOrder()).asIntBuffer();
                    ib.get(fr.raw, 0, n);   // one straight memory copy, nothing else on the render thread
                    fr.w = w; fr.h = h; fr.nanos = now;
                    if (queue.offer(fr)) captured++; else { dropped++; pool.offer(fr); }
                } catch (Throwable t) {
                    pool.offer(fr);
                } finally {
                    capturePending = false;
                    addCost(System.nanoTime() - c0);
                }
            }, 0);
            addCost(System.nanoTime() - now);
        } catch (Throwable t) {
            pool.offer(fr);
            capturePending = false;
        }
        long step = 1_000_000_000L / capFps;
        long interval = smooth ? Math.max(step, costEmaNs * 4) : step;   // overhead stays below about 25%
        nextCaptureNanos = Math.max(nextCaptureNanos + interval, now + interval / 2);
    }

    private static void addCost(long ns) { costEmaNs = (long) (costEmaNs * 0.8 + ns * 0.2); }

    // ---------------------------------------------------------------- worker threads

    private static Sink openSink(File dir, String stamp) throws Exception {
        String reason = null;
        if (useMp4) {
            if (NativeEnc.available()) {
                try {
                    return Mp4Sink.open(new File(dir, "Recording_" + stamp + ".mp4"), outW, outH, outFps, bitrate, RATE, soundOn ? 2 : 0, startNanos, swapColors);
                } catch (Throwable t) { reason = t.getMessage(); }
            } else if (NativeEnc.isAndroid()) {
                reason = NativeEnc.whyNot();
            }
            if (reason != null) say("Phone MP4 encoder not available (" + reason + "). Saving as AVI instead.");
        }
        return new AviSink(dir, stamp, outW, outH, capFps, jpegQ, swapColors, mp4After, startNanos, RATE, soundOn ? 2 : 0);
    }

    private static void videoMain() {
        NativeEnc.tune();
        try {
            String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
            try {
                sink = openSink(recordingsDir(), stamp);
            } catch (Throwable t) {
                say("Could not start recording: " + t.getMessage());
                recording = false;
                return;
            }
            readyNanos = System.nanoTime();
            interp = wantOut && sink.canBlend();
            if (wantOut && !interp) say("Smooth " + outFps + " fps result needs the phone MP4 encoder, so this video stays at " + capFps + " fps.");
            say("Recording started: " + sink.describe() + (interp ? ", recording " + capFps + " fps, video result " + outFps + " fps" : ", up to " + capFps + " fps"));
            if (soundOn) { audioRun = true; aWorker = new Thread(Recorder::audioMain, "ChuklRecorder-Audio"); aWorker.start(); }
            sinkReady = true;
            if (interp) smoothLoop(); else
            while (recording || !queue.isEmpty()) {
                RawFrame fr = queue.poll(100, TimeUnit.MILLISECONDS);
                if (fr == null) continue;
                try { sink.video(fr); }
                catch (Throwable t) { say("Recording error: " + t.getMessage()); recording = false; }
                finally { pool.offer(fr); }
            }
        } catch (Throwable t) {
            say("Recording error: " + t);
        } finally {
            finish();
        }
    }

    /**
     * Makes the video result run at the higher fps while the game is recorded at the normal fps.
     * Every output tick shows the game as it was a short moment ago (latencyNs), mixed from the two recorded
     * frames around that moment. Sound is delayed by the same amount so picture and sound stay together.
     */
    private static void smoothLoop() throws Exception {
        final long tick = 1_000_000_000L / outFps;
        RawFrame a = null, b = null;
        long next = System.nanoTime();
        while (recording || !queue.isEmpty()) {
            long now = System.nanoTime();
            long wait = next - now;
            RawFrame fr = queue.poll(Math.max(0L, Math.min(wait, 20_000_000L)), TimeUnit.NANOSECONDS);
            if (fr != null) {
                if (a != null) pool.offer(a);
                a = b; b = fr;
                continue;
            }
            now = System.nanoTime();
            if (now < next) continue;
            if (b != null) {
                long g = next - latencyNs;
                try {
                    if (a == null || g >= b.nanos) sink.video(b);
                    else if (g <= a.nanos) sink.video(a);
                    else sink.videoBlend(a, b, (float) ((double) (g - a.nanos) / (double) (b.nanos - a.nanos)));
                } catch (Throwable t) { say("Recording error: " + t.getMessage()); recording = false; }
            }
            next += tick;
            now = System.nanoTime();
            if (next < now - 3 * tick) next = now;     // encoder fell behind: skip ahead instead of rushing
        }
        if (a != null) pool.offer(a);
        if (b != null) pool.offer(b);
    }

    private static void audioMain() {
        NativeEnc.tune();
        AudioMixer mixer = new AudioMixer(RATE);
        byte[] buf = new byte[4096 * 4];
        long aStart = System.nanoTime(), produced = 0;
        long offsetUs = (aStart - startNanos) / 1000L + (interp ? latencyNs / 1000L : 0L);
        while (audioRun) {
            long due = (System.nanoTime() - aStart) * RATE / 1_000_000_000L - produced;
            if (due >= 441) {                          // at least 10 ms
                int n = (int) Math.min(due, 2048);
                int len = mixer.mixInto(buf, n);
                Sink s = sink;
                if (s != null) s.audio(buf, len, offsetUs + produced * 1_000_000L / RATE);
                produced += n;
            } else {
                try { Thread.sleep(4); } catch (InterruptedException ignored) { }
            }
        }
    }

    private static void finish() {
        recording = false; sinkReady = false;
        AudioMixer.capturing = false;
        audioRun = false;
        try { if (aWorker != null) aWorker.join(5000); } catch (InterruptedException ignored) { }
        aWorker = null;
        Sink s = sink;
        if (s != null) {
            try { s.close(); } catch (Throwable t) { say("Saving problem: " + t.getMessage()); }
            lastFile = s.fileName();
            double secs = Math.max(0.1, (System.nanoTime() - readyNanos) / 1e9);
            String extra = "";
            if (toMovies && NativeEnc.isAndroid() && lastFile.endsWith(".mp4")) {
                String c = copyToMovies(new File(recordingsDir(), lastFile));
                if (c != null) extra = " Also copied to " + c + " (gallery and social apps can see it).";
            }
            say(String.format("Saved: recordings/%s. Game ran at about %.0f FPS, recorded at %.0f fps%s (capture cost %.0f ms).%s",
                lastFile, rendered / secs, captured / secs, interp ? ", video result " + outFps + " fps" : "", costEmaNs / 1e6, extra));
        }
        sink = null;
        vWorker = null;
    }

    /** Best effort: Android galleries and social apps look in Movies. */
    private static String copyToMovies(File f) {
        try {
            File dir = new File("/storage/emulated/0/Movies/ChuklRecorder");
            if (!dir.isDirectory() && !dir.mkdirs()) return null;
            File out = new File(dir, f.getName());
            Files.copy(f.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            try {
                new ProcessBuilder("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                    "-d", "file://" + out.getAbsolutePath()).redirectErrorStream(true).start();
            } catch (Throwable ignored) { }
            return "Movies/ChuklRecorder/" + out.getName();
        } catch (Throwable t) {
            return null;
        }
    }

    public static void say(String msg) {
        if (!RecorderConfig.get().showMessages) return;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.gui != null) mc.gui.getChat().addMessage(Component.literal("[Recorder] " + msg));
        });
    }

    private Recorder() { }
}
