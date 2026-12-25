package dev.activityv4.waypoint;

import java.util.Objects;
import java.util.UUID;

public record Waypoint(UUID id, String name, String dimension, int x, int y, int z, int score, boolean yKnown, String source, String detail) {
    public static final String OVERWORLD = "minecraft:overworld";
    public static final String NETHER = "minecraft:the_nether";
    public static final String END = "minecraft:the_end";
    public static final String UNKNOWN = "activityv4:unknown";

    public Waypoint(UUID waypointId, String waypointName, String dimensionId, int blockX, int blockY, int blockZ, int baseScore) {
        this(waypointId, waypointName, dimensionId, blockX, blockY, blockZ, baseScore, true, baseScore > 0 ? "Base Finder" : "Manual", "");
    }

    public Waypoint(UUID id, String name, String dimension, int x, int y, int z, int score, boolean yKnown, String source, String detail) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(dimension);
        String cleanedName = Waypoint.cleanName(name);
        String cleanedSource = Waypoint.clean(source == null ? "Manual" : source, 64);
        String cleanedDetail = Waypoint.clean(detail == null ? "" : detail, 512);
        if (!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("Invalid dimension");
        }
        if (Math.abs((long)x) > 30000000L || Math.abs((long)z) > 30000000L || Math.abs((long)y) > 4096L) {
            throw new IllegalArgumentException("Coordinates are outside the supported range");
        }
        if (score < 0) {
            throw new IllegalArgumentException("Invalid base score");
        }
        this.id = id;
        this.name = cleanedName;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.score = score;
        this.yKnown = yKnown;
        this.source = cleanedSource;
        this.detail = cleanedDetail;
    }

    public WaypointTarget target(String currentDimension) {
        if (this.dimension.equals(UNKNOWN)) {
            return null;
        }
        if (this.dimension.equals(currentDimension)) {
            return new WaypointTarget(this.x, this.y, this.z, false, this.yKnown);
        }
        if (this.dimension.equals(OVERWORLD) && currentDimension.equals(NETHER)) {
            return new WaypointTarget(Math.floorDiv(this.x, 8), this.y, Math.floorDiv(this.z, 8), true, this.yKnown);
        }
        if (this.dimension.equals(NETHER) && currentDimension.equals(OVERWORLD)) {
            return new WaypointTarget((long)this.x * 8L, this.y, (long)this.z * 8L, true, this.yKnown);
        }
        return null;
    }

    public String coordinates() {
        int zValue = this.z;
        String yText = this.yKnown ? Integer.toString(this.y) : "?";
        int xValue = this.x;
        return xValue + " " + yText + " " + zValue;
    }

    public boolean isBase() {
        return this.score > 0;
    }

    public static String dimensionName(String dimensionId) {
        return switch (dimensionId) {
            case OVERWORLD -> "Overworld";
            case NETHER -> "Nether";
            case END -> "The End";
            case UNKNOWN -> "Unspecified";
            default -> dimensionId;
        };
    }

    public static String distanceLabel(double distanceBlocks) {
        long roundedBlocks = Math.max(0L, Math.round(distanceBlocks));
        if (roundedBlocks < 1000L) {
            String unit = roundedBlocks == 1L ? " block" : " blocks";
            long blockCount = roundedBlocks;
            return blockCount + unit;
        }
        if (roundedBlocks >= 999950L) {
            String millionsText = Waypoint.compact(Math.round((double)roundedBlocks / 100000.0));
            return millionsText + "m blocks";
        }
        String thousandsText = Waypoint.compact(Math.round((double)roundedBlocks / 100.0));
        return thousandsText + "k blocks";
    }

    private static String compact(long tenths) {
        String scoreText;
        long whole = tenths / 10L;
        long fraction = tenths % 10L;
        if (fraction == 0L) {
            scoreText = Long.toString(whole);
        } else {
            long fractionDigit = fraction;
            long wholePart = whole;
            scoreText = wholePart + "." + fractionDigit;
        }
        return scoreText;
    }

    private static String cleanName(String rawName) {
        String cleaned = Waypoint.clean(Objects.requireNonNull(rawName), 48);
        if (cleaned.isEmpty()) {
            return "Waypoint";
        }
        return cleaned;
    }

    private static String clean(String text, int maxLength) {
        String stripped = text.replaceAll("[\\p{Cntrl}\u00a7]", " ").strip();
        return stripped.codePointCount(0, stripped.length()) > maxLength ? stripped.substring(0, stripped.offsetByCodePoints(0, maxLength)) : stripped;
    }

    public record WaypointTarget(long x, int y, long z, boolean scaled, boolean yKnown) {
        public WaypointTarget(long targetX, int targetY, long targetZ, boolean isScaled) {
            this(targetX, targetY, targetZ, isScaled, true);
        }

        public double distance(double fromX, double fromY, double fromZ) {
            if (!this.yKnown) {
                return Math.hypot((double)this.x + 0.5 - fromX, (double)this.z + 0.5 - fromZ);
            }
            return Math.sqrt(Math.pow((double)this.x + 0.5 - fromX, 2.0) + Math.pow((double)this.y + 0.5 - fromY, 2.0) + Math.pow((double)this.z + 0.5 - fromZ, 2.0));
        }
    }
}
