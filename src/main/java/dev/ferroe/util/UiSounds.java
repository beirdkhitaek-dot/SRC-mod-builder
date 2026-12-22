package dev.ferroe.util;

import dev.ferroe.theme.SoundSettings;

public final class UiSounds {
    private static SoundSettings settings = new SoundSettings();
    private static long lastHoverNanos;

    private UiSounds() {}

    public static void init(SoundSettings soundSettings) {
        settings = soundSettings;
    }

    private static boolean enabled() {
        return settings != null && Boolean.TRUE.equals(settings.uiSounds.get());
    }

    public static void guiOpen() {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void guiClose() {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void hover() {
        if (!enabled()) {
            return;
        }
        long now = System.nanoTime();
        if (now - lastHoverNanos >= 45_000_000L) {
            lastHoverNanos = now;
        }
    }

    public static void toggle(boolean enabledState) {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void checkbox(boolean checked) {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void select() {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void sliderTick(float normalized) {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void keybindListen() {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void keybindSet() {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void panelCollapse() {
        if (enabled()) { /* no-op without ogg assets */ }
    }

    public static void notification(boolean enabledState) {
        if (enabled()) { /* no-op without ogg assets */ }
    }
}
