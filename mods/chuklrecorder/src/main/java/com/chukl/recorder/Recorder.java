package com.chukl.recorder;

import com.chukl.recorder.config.RecorderConfig;
import com.chukl.recorder.encode.AviWriter;
import com.chukl.recorder.encode.JpegEncoder;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Records the finished game frame (world + HUD + menus) to recordings/ inside the instance folder.
 * Capture happens on the render thread, encoding on a separate low-priority thread, so the game keeps running.
 */
public final class Recorder {
    private static final long SPLIT_BYTES = 1_500_000_000L; // start a new file before AVI's 2 GB limit

    private static final class Frame { int[] px; long nanos; }

    private static volatile boolean recording;
    private static volatile boolean capturePending;
    private static volatile long startNanos, nextCaptureNanos;
    private static volatile long framesWritten;
    private static volatile String lastFile = "";
    private static volatile int dropped;

    private static ArrayBlockingQueue<Frame> queue, pool;
    private static Thread worker;
    private static int outW, outH, outFps;

    public static boolean isRecording() { return recording; }
    public static long elapsedSeconds() { return recording ? (System.nanoTime() - startNanos) / 1_000_000_000L : 0; }
    public static int droppedFrames() { return dropped; }
    public static File recordingsDir() { return new File(FabricLoader.getInstance().getGameDir().toFile(), "recordings"); }

    public static void toggle() { if (recording) stop(); else start(); }

    public static synchronized void start() {
        if (recording) return;
        Minecraft mc = Minecraft.getInstance();
        RecorderConfig cfg = RecorderConfig.get();
        int fw = mc.getMainRenderTarget().width, fh = mc.getMainRenderTarget().height;
        outW = Math.max(16, ((int) (fw * cfg.size.scale)) & ~1);
        outH = Math.max(16, ((int) (fh * cfg.size.scale)) & ~1);
        outFps = cfg.fps;
        queue = new ArrayBlockingQueue<>(3);
        pool = new ArrayBlockingQueue<>(5);
        for (int i = 0; i < 5; i++) { Frame f = new Frame(); f.px = new int[outW * outH]; pool.add(f); }
        dropped = 0; framesWritten = 0; capturePending = false;
        startNanos = System.nanoTime(); nextCaptureNanos = startNanos;
        final int jpegQ = cfg.quality.jpeg;
        final boolean mp4 = cfg.convertToMp4;
        recording = true;
        worker = new Thread(() -> encodeLoop(jpegQ, mp4), "ChuklRecorder-Encoder");
        worker.setPriority(Thread.NORM_PRIORITY - 2);
        worker.setDaemon(false);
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

    /** Called once per rendered frame, after the whole frame is drawn. */
    public static void onFrameRendered() {
        if (!recording || capturePending) return;
        long now = System.nanoTime();
        if (now < nextCaptureNanos) return;
        long step = 1_000_000_000L / outFps;
        nextCaptureNanos = Math.max(nextCaptureNanos + step, now - step); // don't try to "catch up" in a burst
        Frame fr = pool.poll();
        if (fr == null) { dropped++; return; }
        capturePending = true;
        final long ts = now;
        try {
            Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget(), img -> {
                try { fill(fr, img, ts); }
                catch (Throwable t) { pool.offer(fr); }
                finally { img.close(); capturePending = false; }
            });
        } catch (Throwable t) {
            pool.offer(fr);
            capturePending = false;
        }
    }

    private static void fill(Frame fr, NativeImage img, long ts) {
        int sw = img.getWidth(), sh = img.getHeight();
        int[] px = fr.px;
        if (sw == outW * 2 && sh == outH * 2) {
            for (int y = 0; y < outH; y++)
                for (int x = 0; x < outW; x++) {
                    int a = img.getPixel(2 * x, 2 * y), b = img.getPixel(2 * x + 1, 2 * y);
                    int c = img.getPixel(2 * x, 2 * y + 1), d = img.getPixel(2 * x + 1, 2 * y + 1);
                    int r = ((a & 255) + (b & 255) + (c & 255) + (d & 255)) >> 2;
                    int g = (((a >> 8) & 255) + ((b >> 8) & 255) + ((c >> 8) & 255) + ((d >> 8) & 255)) >> 2;
                    int bl = (((a >> 16) & 255) + ((b >> 16) & 255) + ((c >> 16) & 255) + ((d >> 16) & 255)) >> 2;
                    px[y * outW + x] = (r << 16) | (g << 8) | bl;
                }
        } else {
            for (int y = 0; y < outH; y++) {
                int sy = Math.min(sh - 1, y * sh / outH);
                for (int x = 0; x < outW; x++) {
                    int p = img.getPixel(Math.min(sw - 1, x * sw / outW), sy); // ABGR
                    px[y * outW + x] = ((p & 255) << 16) | (p & 0xFF00) | ((p >> 16) & 255);
                }
            }
        }
        fr.nanos = ts;
        if (!queue.offer(fr)) { dropped++; pool.offer(fr); }
    }

    private static void encodeLoop(int jpegQ, boolean mp4) {
        JpegEncoder enc = new JpegEncoder();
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
                while (av.frames() < idx - 1) av.repeatFrame();   // lag -> keep correct playback speed
                byte[] jpg = enc.encode(fr.px, outW, outH, jpegQ);
                pool.offer(fr);
                av.writeFrame(jpg);
                framesWritten++;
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
