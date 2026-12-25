package dev.activityv4.ui.theme;

public enum ThemeStyle {
    Blocky("Blocky"),
    Clean("Clean");

    private final String title;

    private ThemeStyle(String displayName) {
        this.title = displayName;
    }

    public String toString() {
        return this.title;
    }

    public static boolean isClean() {
        return ThemeSettings.style == Clean;
    }
}
