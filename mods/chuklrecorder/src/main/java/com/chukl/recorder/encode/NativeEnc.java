package com.chukl.recorder.encode;

import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Bridge to libchuklrec.so (Android hardware H.264/AAC encoder). Loads itself; returns false when not available. */
public final class NativeEnc {
    private static int state;           // 0 = not tried, 1 = ready, -1 = unavailable
    private static String why = "";

    public static native int ping();
    public static native String error();
    public static native long start(String path, int w, int h, int fps, int videoBitrate, int sampleRate, int channels, long startUs);
    public static native boolean video(long handle, int[] raw, int srcW, int srcH, boolean swapRedBlue);
    public static native boolean videoBlend(long handle, int[] rawA, int[] rawB, int srcW, int srcH, boolean swapRedBlue, int mix256);
    public static native boolean audio(long handle, byte[] pcm, int len, long ptsUs);
    public static native void stop(long handle);
    public static native void tuneThread();

    public static synchronized boolean available() {
        if (state == 0) state = load() ? 1 : -1;
        return state == 1;
    }

    public static String whyNot() { return why; }

    public static boolean isAndroid() {
        return System.getenv("ANDROID_ROOT") != null || new File("/system/bin/app_process").exists();
    }

    /** Lower priority + prefer slow cores for the calling thread (no-op when the library is missing). */
    public static void tune() {
        if (available()) { try { tuneThread(); } catch (Throwable ignored) { } }
    }

    private static boolean load() {
        try {
            String arch = System.getProperty("os.arch", "");
            if (!isAndroid()) { why = "not Android"; return false; }
            if (!(arch.contains("aarch64") || arch.contains("arm64"))) { why = "unsupported CPU " + arch; return false; }
            File gameDir = FabricLoader.getInstance().getGameDir().toFile();
            String[] dirs = {
                System.getProperty("java.io.tmpdir"), System.getenv("TMPDIR"), System.getenv("HOME"),
                System.getProperty("user.home"), new File(gameDir, ".chuklrec").getPath()
            };
            Throwable last = null;
            for (String d : dirs) {
                if (d == null || d.isEmpty()) continue;
                try {
                    File dir = new File(d);
                    dir.mkdirs();
                    File out = new File(dir, "libchuklrec-" + Long.toHexString(System.nanoTime()) + ".so");
                    try (InputStream in = NativeEnc.class.getResourceAsStream("/natives/arm64-v8a/libchuklrec.so")) {
                        if (in == null) { why = "native library missing in jar"; return false; }
                        Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    }
                    out.setExecutable(true, false);
                    System.load(out.getAbsolutePath());
                    out.deleteOnExit();
                    if (ping() == 1) return true;
                } catch (Throwable t) { last = t; }
            }
            why = "could not load native library" + (last != null ? " (" + last.getClass().getSimpleName() + ": " + last.getMessage() + ")" : "");
            return false;
        } catch (Throwable t) {
            why = String.valueOf(t);
            return false;
        }
    }

    private NativeEnc() { }
}
