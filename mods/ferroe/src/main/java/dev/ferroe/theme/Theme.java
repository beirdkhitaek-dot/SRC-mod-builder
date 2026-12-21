package dev.ferroe.theme;

import dev.ferroe.util.Colors;

/** Matte dark-purple palette — flat surfaces, accent used sparingly. */
public class Theme {
    private final String name;
    private int accent;
    private final boolean custom;

    public Theme(String name, int accent, boolean custom) {
        this.name = name;
        this.accent = accent;
        this.custom = custom;
    }

    public String getName() { return name; }
    public int accent() { return accent; }

    public void setAccent(int accent) {
        this.accent = accent;
    }

    public boolean isCustom() { return custom; }

    public int accentBright() {
        return Colors.lerp(accent(), Colors.rgb(228, 220, 245), 0.3F);
    }

    public int accentSoft() {
        return Colors.rgb(167, 139, 250);
    }

    public int accentDark() {
        return Colors.rgb(124, 58, 237);
    }

    public int accentHover() {
        return Colors.withAlpha(accent(), 0.28F);
    }

    public int surfaceHeader() {
        return Colors.withAlpha(Colors.rgb(15, 14, 22), 0.99F);
    }

    public int surfaceBody() {
        return Colors.withAlpha(Colors.lerp(Colors.rgb(12, 11, 17), accent(), 0.03F), 0.99F);
    }

    public int searchFieldFill() {
        return Colors.withAlpha(Colors.rgb(8, 8, 16), 0.9F);
    }

    public int sliderTrack() {
        return Colors.withAlpha(Colors.rgb(6, 6, 14), 0.92F);
    }

    public int border() {
        return Colors.withAlpha(Colors.rgb(38, 34, 52), 0.55F);
    }

    public int borderHover() {
        return Colors.withAlpha(Colors.rgb(48, 44, 64), 0.65F);
    }

    public int divider() {
        return Colors.withAlpha(Colors.rgb(52, 48, 68), 0.42F);
    }

    /** Category / header icons — neutral, never accent-tinted. */
    public int iconColor() {
        return Colors.rgb(132, 128, 148);
    }

    public int iconColorHover() {
        return Colors.rgb(188, 184, 200);
    }

    /** Animated row hover — purple lift, never white. */
    public int rowHover(float t) {
        return Colors.withAlpha(Colors.lerp(Colors.rgb(13, 12, 19), accent(), 0.14F), t * 0.82F);
    }

    /** Enabled module row — subtle purple wash so active modules stand out. */
    public int moduleRowActiveFill(float t) {
        return Colors.withAlpha(Colors.lerp(Colors.rgb(12, 11, 17), accent(), 0.07F + 0.05F * t), 0.64F);
    }

    public int background() { return surfaceBody(); }
    public int backgroundTo() { return surfaceBody(); }
    public int headerTop() { return surfaceHeader(); }
    public int headerBottom() { return surfaceHeader(); }

    public int toggleTrackOff() {
        return Colors.rgb(38, 40, 52);
    }

    public int toggleTrackOn() {
        return Colors.withAlpha(Colors.lerp(accentDark(), accent(), 0.55F), 0.92F);
    }

    public int toggleKnobOff() {
        return Colors.rgb(108, 112, 128);
    }

    public int toggleKnobOn() {
        return Colors.rgb(245, 240, 255);
    }

    public int textPrimary() { return Colors.rgb(232, 230, 240); }
    public int textMuted() { return Colors.rgb(132, 128, 148); }
    public int textDisabled() { return Colors.rgb(82, 78, 96); }
    public int statusEnabled() { return accentSoft(); }
    public int statusDisabled() { return Colors.rgb(58, 56, 68); }
}
