package com.petey.paid.mobile;

import java.util.Locale;
import java.util.Map;

/**
 * Tells whether the game runs under an Android launcher (PojavLauncher, ZalithLauncher, FCL, ...).
 *
 * Override from the launcher's JVM arguments: -Dpetey.mobile=true or -Dpetey.mobile=false
 */
public final class MobileDetect {
    private static final String[] ENV_PREFIXES = {"POJAV", "ZALITH", "FCL_", "MOBILEGLUES", "MG_DIR_PATH"};
    private static final String[] PATH_HINTS = {
        "/data/data/", "/data/user/", "/data/app/", "/storage/emulated/", "/sdcard",
        "net.kdt.pojavlaunch", "com.movtery", "com.tungsten", "pojav", "zalith"
    };

    private static final String REASON;
    private static final boolean MOBILE;

    static {
        String reason;
        try {
            reason = detect();
        } catch (Throwable t) {
            reason = null;
        }
        REASON = reason;
        MOBILE = reason != null;
    }

    private MobileDetect() {}

    /** True on Pojav / Android launchers. */
    public static boolean isMobile() {
        return MOBILE;
    }

    /** Why it was detected as mobile, or null on desktop. */
    public static String reason() {
        return REASON;
    }

    private static String detect() {
        String forced = System.getProperty("petey.mobile");
        if (forced != null) {
            return Boolean.parseBoolean(forced) ? "-Dpetey.mobile=true" : null;
        }

        String osName = lower(System.getProperty("os.name"));
        String vendor = lower(System.getProperty("java.vendor")) + " " + lower(System.getProperty("java.vm.vendor"));
        if (osName.contains("android") || vendor.contains("android")) {
            return "os.name / java.vendor says Android";
        }

        Map<String, String> env = System.getenv();
        for (String key : env.keySet()) {
            String upper = key.toUpperCase(Locale.ROOT);
            for (String prefix : ENV_PREFIXES) {
                if (upper.startsWith(prefix)) {
                    return "environment variable " + key;
                }
            }
        }

        for (Object key : System.getProperties().keySet()) {
            String k = lower(String.valueOf(key));
            if (k.contains("pojav") || k.contains("zalith")) {
                return "system property " + key;
            }
        }

        String[] pathProps = {"java.home", "user.home", "user.dir", "java.library.path", "java.io.tmpdir"};
        for (String prop : pathProps) {
            String value = lower(System.getProperty(prop));
            for (String hint : PATH_HINTS) {
                if (value.contains(hint)) {
                    return prop + " contains " + hint;
                }
            }
        }
        String ld = lower(env.get("LD_LIBRARY_PATH"));
        if (ld.contains("/data/data/") || ld.contains("/data/app/")) {
            return "LD_LIBRARY_PATH points into /data";
        }

        // Last guess: 64-bit ARM Linux with no desktop session. Phones look like this, a desktop does not.
        String arch = lower(System.getProperty("os.arch"));
        boolean arm = arch.equals("aarch64") || arch.equals("arm64");
        if (arm && osName.contains("linux") && env.get("DISPLAY") == null && env.get("WAYLAND_DISPLAY") == null) {
            return "os.arch " + arch + " on Linux without a desktop session";
        }
        return null;
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
