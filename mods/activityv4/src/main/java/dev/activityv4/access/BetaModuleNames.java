package dev.activityv4.access;

import java.util.Locale;
import java.util.Set;

public final class BetaModuleNames {
    public static boolean betaName(String moduleName) {
        if (moduleName == null) {
            return false;
        }
        String normalized = moduleName.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
        return Set.of("blockactivity", "particleactivity", "entityhistory", "activityradar", "lightchangereplay", "chunkhistory", "sculkvibrationmap").contains(normalized);
    }
}
