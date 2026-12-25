package dev.activityv4.feature.option;

import java.util.Objects;

public final class SettingsChangeNotifier {
    private static Runnable changed = () -> {};

    private SettingsChangeNotifier() {
    }

    public static void onChange(Runnable listener) {
        changed = Objects.requireNonNull(listener);
    }

    public static void initialize() {
    }

    public static void notifyChanged() {
        changed.run();
    }

    public static void flush() {
        changed.run();
    }
}
