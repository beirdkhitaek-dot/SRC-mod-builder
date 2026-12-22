package dev.ferroe.theme;

import dev.ferroe.util.Colors;

public class RainbowTheme extends Theme {
    public RainbowTheme() {
        super("Rainbow", Colors.rgb(168, 85, 247), false);
    }

    @Override
    public int accent() {
        double seconds = (System.nanoTime() % 1_000_000_000_000L) / 1.0E9;
        return Colors.hsvToRgb((float) (seconds * 36.0 % 360.0), 0.72F, 1.0F);
    }
}
