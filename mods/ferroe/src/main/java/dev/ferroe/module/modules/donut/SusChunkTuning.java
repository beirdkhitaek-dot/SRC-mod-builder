package dev.ferroe.module.modules.donut;

/**
 * Maps the Sus Chunk Finder {@code Sensitivity} slider to concrete scan thresholds
 * for plants, geodes, light bypass, and vote grouping.
 */
final class SusChunkTuning {
    private static final int MAX = 20;

    private SusChunkTuning() {
    }

    static int clampSens(int sensitivity) {
        return Math.clamp(sensitivity, 1, MAX);
    }

    /** 0 at sensitivity 1, 1 at sensitivity 20. */
    private static float strictness(int sensitivity) {
        return (clampSens(sensitivity) - 1) / 19.0f;
    }

    private static int lerp(int atSens1, int atSens20, int sensitivity) {
        float t = strictness(sensitivity);
        return Math.round(atSens1 + (atSens20 - atSens1) * t);
    }

    /** Total column-run score required before a plant flag can stick. */
    static int growthScoreRequired(int sensitivity) {
        return lerp(24, 100, sensitivity);
    }

    static int vineMinRun(int sensitivity) {
        return lerp(34, 50, sensitivity);
    }

    static int vineMinColumns(int sensitivity) {
        return lerp(2, 4, sensitivity);
    }

    static int caveVineMinRun(int sensitivity) {
        return lerp(8, 18, sensitivity);
    }

    static int caveVineMinColumns(int sensitivity) {
        return lerp(2, 3, sensitivity);
    }

    static int kelpMinRun(int sensitivity) {
        return lerp(24, 36, sensitivity);
    }

    static int kelpMinColumns(int sensitivity) {
        return lerp(1, 3, sensitivity);
    }

    static int bambooMinRun(int sensitivity) {
        return lerp(12, 15, sensitivity);
    }

    static int bambooMaxRun(int sensitivity) {
        return 16;
    }

    static int bambooMinColumns(int sensitivity) {
        return lerp(2, 4, sensitivity);
    }

    static int cocoaMin(int sensitivity) {
        return lerp(4, 12, sensitivity);
    }

    /** Higher sensitivity = more stripped faces required before flagging. */
    static int strippedThreshold(int sensitivity) {
        return Math.max(1, lerp(1, 7, sensitivity));
    }

    /** Amethyst cluster BFS size — higher sensitivity needs a larger cluster. */
    static int clusterThreshold(int sensitivity) {
        return Math.max(4, lerp(4, 16, sensitivity));
    }

    /** Minimum overlapping geode votes in a dense group before a macro is flagged. */
    static int geodeVoteThreshold(int sensitivity) {
        return Math.max(2, lerp(2, 6, sensitivity));
    }

    static int grownClustersRequired(int sensitivity) {
        return Math.max(2, lerp(2, 5, sensitivity));
    }

    static int hiddenGeodeCellsRequired(int baseCount, int sensitivity) {
        float scale = lerp(40, 100, sensitivity) / 100.0f;
        return Math.max(1, Math.round(baseCount * scale));
    }

    static int harvestClusterNeed(int sensitivity) {
        return Math.max(2, strippedThreshold(sensitivity) - 1);
    }

    static String signalFamily(String reason) {
        if (reason == null) {
            return "plant";
        }
        if (reason.startsWith("Stripped Geode") || reason.startsWith("Grown Geode")
                || reason.startsWith("Hidden Geode") || reason.startsWith("Harvested Geode")
                || reason.startsWith("Raided Geode") || reason.startsWith("Amethyst Cluster")) {
            return "geode";
        }
        if (reason.startsWith("Rotated deepslate") || reason.startsWith("Beehive")) {
            return "base";
        }
        return "plant";
    }
}
