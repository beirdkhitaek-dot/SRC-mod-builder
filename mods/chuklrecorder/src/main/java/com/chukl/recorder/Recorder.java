package com.chukl.recorder;

import com.chukl.recorder.config.RecorderConfig;
import com.chukl.recorder.encode.AviWriter;
import com.chukl.recorder.encode.JpegEncoder;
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
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Records the finished game frame (world + HUD + menus) to recordings/ inside the instance folder.
 *
 * Performance design (important on phones):
 *  - the render thread only issues one GPU->memory copy and does one straight memory copy (no per-pixel loops)
 *  - flipping, downscaling, colour conversion and JPEG encoding all happen on a separate thread
 *  - "smooth gameplay first" lowers the recording rate by itself when capturing costs the game too much
 */
public final class Recorder {
    private static final long SPLIT_BYTES = 1_500_000_000L; // start a new file before AVI's 2 GB limit

    private static final class Frame { int[] raw; int w, h; long nanos; }

    private static volatile boolean recording;
    private static volatile boolean capturePending;
    private static volatile long startNanos, nextCaptureNanos;
    private static volatile String lastFile = "";
    private static volatile int dropped;
    private static volatile long costEmaNs = 2_000_000L;

    private static ArrayBlockingQueue<Frame> queue, pool;
    private static Thread worker;
    private static int outW, outH, outFps;
    private static boolean smooth, swapColors;
    private static GpuBuffer readback;

    public static boolean isRecording() { return recording; }
    public static long elapsedSeconds() { return recording ? (System.nanoTime() - startNanos) / 1_000_000_000L : 0; }
    public static int droppedFrames() { return dropped; }
    public static File recordingsDir() { return new File(FabricLoader.getInstance().getGameDir().toFile(), "recordings"); }

    public static void toggle() { if (recording) stop(); else start(); }

    public static synchronized void start() {
        if (recording) return;
        Minecraft mc = Minecraft.getInstance();
        RecorderConfig cfg = RecorderConfig.get();
        GpuTexture tex = mc.getMainRenderTarget().getColorTexture();
        if (tex == null || tex.getFormat().pixelSize() != 4) { say("Cannot record on this graphics setup"); return; }
        int fw = tex.getWidth(0), fh = tex.getHeight(0);
        outW = Math.max(16, ((int) (fw * cfg.size.scale)) & ~1);
        outH = Math.max(16, ((int) (fh * cfg.size.scale)) & ~1);
        outFps = cfg.fps;
        smooth = cfg.smoothGameplay;
        swapColors = cfg.swapRedBlue;
        queue = new ArrayBlockingQueue<>(2);
        pool = new ArrayBlockingQueue<>(3);
        for (int i = 0; i < 3; i++) { Frame f = new Frame(); f.raw = new int[fw * fh]; pool.add(f); }
        dropped = 0; capturePending = false; costEmaNs = 2_000_000L;
        startNanos = System.nanoTime(); nextCaptureNanos = startNanos;
        final int jpegQ = cfg.quality.jpeg;
        final boolean mp4 = cfg.convertToMp4;
        recording = true;
        worker = new Thread(() -> encodeLoop(jpegQ, mp4), "ChuklRecorder-Encoder");
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
        say("Recording started (" + outW + "x" + outH + ", " + outFps + " fps)");
    }

    public static synchronized void stop() {
        if (!recording) return;
        recording = false;
        Thread t = worker;
        try { if (t != null) t.join(15000); } catch (InterruptedException ignored) { }
        say("Saved: recordings/" + lastFile);
    }

    /** Called once per rendered frame, after the whole frame is drawn (render thread). */
    public static void onFrameRendered() {
        if (!recording || capturePending) return;
        long now = System.nanoTime();
        if (now < nextCaptureNanos) return;
        Frame fr = pool.poll();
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
                    if (!queue.offer(fr)) { dropped++; pool.offer(fr); }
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
        long step = 1_000_000_000L / outFps;
        // Smooth gameplay first: keep recording overhead around 1/8 of the time at most
        long interval = smooth ? Math.max(step, costEmaNs * 8) : step;
        nextCaptureNanos = Math.max(nextCaptureNanos + interval, now + interval / 2);
    }

    private static void addCost(long ns) { costEmaNs = (long) (costEmaNs * 0.8 + ns * 0.2); }

    /** Worker thread: flip + downscale + colour convert (raw GPU ints are 0xAABBGGRR). */
    private static void toRgb(Frame f, int[] out) {
        final int sw = f.w, sh = f.h;
        final int[] src = f.raw;
        final boolean swap = swapColors;
        final boolean same = sw == outW && sh == outH;
        for (int y = 0; y < outH; y++) {
            int sy0 = same ? y : (int) ((long) y * sh / outH);
            int sy1 = Math.min(sh - 1, sy0 + 1);
            int r0 = (sh - 1 - sy0) * sw, r1 = (sh - 1 - sy1) * sw; // GPU rows start at the bottom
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

    private static void encodeLoop(int jpegQ, boolean mp4) {
        JpegEncoder enc = new JpegEncoder();
        int[] rgb = new int[outW * outH];
        AviWriter av = null;
        File current = null;
        long segStart = startNanos;
        try {
            String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
            int part = 1;
            current = new File(recordingsDir(), "Recording_" + stamp + ".avi");
            av = new AviWriter(current, outW, outH, outFps);
            lastFile = current.getName();
            while (recording || !queue.isEmpty()) {
                Frame fr = queue.poll(100, TimeUnit.MILLISECONDS);
                if (fr == null) continue;
                long idx = Math.round((fr.nanos - segStart) * (double) outFps / 1e9);
                toRgb(fr, rgb);
                pool.offer(fr);
                while (av.frames() < idx - 1) av.repeatFrame();   // lag -> keep correct playback speed
                av.writeFrame(enc.encode(rgb, outW, outH, jpegQ));
                if (av.bytes() > SPLIT_BYTES) {
                    av.close(); finish(current, mp4);
                    part++;
                    current = new File(recordingsDir(), "Recording_" + stamp + "_part" + part + ".avi");
                    av = new AviWriter(current, outW, outH, outFps);
                    lastFile = current.getName();
                    segStart = System.nanoTime();
                }
            }
        } catch (Throwable t) {
            recording = false;
            say("Recording error: " + t);
        } finally {
            try { if (av != null) av.close(); } catch (Throwable ignored) { }
            if (current != null) finish(current, mp4);
        }
    }

    /** If ffmpeg exists on this device, make an MP4 next to the AVI. Silently skipped otherwise. */
    private static void finish(File avi, boolean mp4) {
        if (!mp4 || !avi.exists()) return;
        try {
            File out = new File(avi.getParentFile(), avi.getName().replace(".avi", ".mp4"));
            Process p = new ProcessBuilder("ffmpeg", "-y", "-v", "error", "-i", avi.getAbsolutePath(),
                "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20",
                "-pix_fmt", "yuv420p", "-movflags", "+faststart", out.getAbsolutePath()).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            if (p.waitFor() == 0 && out.length() > 0) { avi.delete(); lastFile = out.getName(); }
            else out.delete();
        } catch (Throwable ignored) { /* no ffmpeg: keep the AVI */ }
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
