package dev.androidcompat;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Improved Android / Pojav compatibility layer.
 * Detects mobile environment and applies safer defaults + guards.
 */
public class NovaAndroidCompat implements ClientModInitializer {

    public static final String MOD_ID = "nova-android-compat";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static boolean isAndroid = false;
    public static boolean isPojav = false;
    public static boolean isMobile = false;

    @Override
    public void onInitializeClient() {
        detectEnvironment();

        LOGGER.info("========================================");
        LOGGER.info(" Nova Android Compat v1.1.1 loaded");
        LOGGER.info(" Android  : {}", isAndroid);
        LOGGER.info(" Pojav    : {}", isPojav);
        LOGGER.info(" Mobile   : {}", isMobile);
        LOGGER.info("========================================");

        if (isMobile) {
            applyMobileFixes();
        } else {
            LOGGER.info("Desktop environment detected – no mobile patches applied.");
        }
    }

    private void detectEnvironment() {
        String osName = System.getProperty("os.name", "").toLowerCase();
        String runtimeName = System.getProperty("java.runtime.name", "").toLowerCase();
        String vmName = System.getProperty("java.vm.name", "").toLowerCase();
        String launcherBrand = System.getProperty("minecraft.launcher.brand", "").toLowerCase();

        // Strong Android indicators
        if (osName.contains("android")
                || runtimeName.contains("android")
                || "dalvik".equals(vmName)
                || existsClass("android.os.Build")
                || existsClass("android.app.Activity")) {
            isAndroid = true;
        }

        // Pojav family + successors
        if (existsClass("net.kdt.pojavlaunch.PojavApplication")
                || existsClass("net.kdt.pojavlaunch.Tools")
                || existsClass("git.artdeell.mojo.launcher")
                || existsClass("com.foldcraftlauncher.FoldCraft")
                || System.getenv("POJAV_RENDERER") != null
                || launcherBrand.contains("pojav")
                || launcherBrand.contains("amethyst")
                || launcherBrand.contains("zalith")
                || launcherBrand.contains("foldcraft")) {
            isPojav = true;
            isAndroid = true;
        }

        // GL4ES is almost always used on mobile Java launchers
        String glLib = System.getProperty("org.lwjgl.opengl.libname", "").toLowerCase();
        if (glLib.contains("gl4es") || glLib.contains("angle")) {
            isPojav = true;
            isAndroid = true;
        }

        isMobile = isAndroid || isPojav;
    }

    private boolean existsClass(String name) {
        try {
            Class.forName(name, false, this.getClass().getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyMobileFixes() {
        try {
            // Soften some system properties that desktop clients assume
            if (System.getProperty("os.name", "").isBlank()) {
                System.setProperty("os.name", "Linux");
            }

            // Reduce chance of aggressive memory behaviour
            System.setProperty("java.awt.headless", "true");

            LOGGER.info("Mobile environment fixes applied.");
        } catch (Throwable t) {
            LOGGER.warn("Some mobile fixes failed (non-fatal): {}", t.toString());
        }
    }

    public static boolean isMobile() {
        return isMobile;
    }
}
