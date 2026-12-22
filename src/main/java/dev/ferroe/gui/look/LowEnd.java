package dev.ferroe.gui.look;

import dev.ferroe.FerroeClient;
import java.util.Locale;

/** Low-end / Android mode: turns off blur, background pictures and glow-type effects. */
public final class LowEnd {
    private static Boolean android;

    private LowEnd() {
    }

    /** True when running under Zalith / Pojav on Android. */
    public static boolean isAndroid() {
        if (android == null) {
            boolean a = false;
            try {
                String osv = System.getProperty("os.version", "").toLowerCase(Locale.ROOT);
                String paths = (System.getProperty("org.lwjgl.librarypath", "") + System.getProperty("java.home", "")
                        + System.getProperty("user.dir", "")).toLowerCase(Locale.ROOT);
                a = osv.contains("android")
                        || System.getenv("POJAV_RENDERER") != null
                        || System.getenv("POJAV_NATIVEDIR") != null
                        || paths.contains("zalith") || paths.contains("pojav");
            } catch (Throwable ignored) {
            }
            android = a;
        }
        return android;
    }

    public static boolean on() {
        try {
            var m = FerroeClient.modules();
            return m != null && m.clickGui != null && m.clickGui.lowEnd.get();
        } catch (Throwable t) {
            return isAndroid();
        }
    }
}
