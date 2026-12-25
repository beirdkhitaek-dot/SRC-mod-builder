package dev.activityv4.finder.activity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ActivityTracker {
    private static final int MAX_PLAYERS = 128;
    private static final int MAX_ACTIVITIES = 256;
    private static final int MAX_SPOTS_PER_PLAYER = 8;
    private static final long SETTLE_MILLIS = 1500L;
    private static final long REVISIT_GAP_MILLIS = 10000L;
    private final LinkedHashMap<UUID, PlayerVisitHistory> players = new LinkedHashMap();
    private final LinkedHashMap<String, ActivityMarker> activities = new LinkedHashMap();

    public void clear() {
        this.players.clear();
        this.activities.clear();
    }

    public void sample(long now, Collection<PlayerSnapshot> snapshots, long retentionMillis) {
        long retention = Math.max(1000L, retentionMillis);
        this.players.entrySet().removeIf(playerEntry -> now - playerEntry.getValue().at >= retention);
        HashSet<UUID> sampledIds = new HashSet<UUID>();
        for (PlayerSnapshot snapshot : snapshots) {
            if (sampledIds.size() >= 128) break;
            if (snapshot == null || snapshot.id == null || !ActivityTracker.valid(snapshot.x, snapshot.y, snapshot.z) || !sampledIds.add(snapshot.id)) continue;
            PlayerVisitHistory tracked = this.players.get(snapshot.id);
            if (tracked == null) {
                ActivityTracker.evictOldest(this.players, 128);
                tracked = new PlayerVisitHistory();
                tracked.settleX = snapshot.x;
                tracked.settleY = snapshot.y;
                tracked.settleZ = snapshot.z;
                tracked.settledAt = now;
                this.players.put(snapshot.id, tracked);
            }
            if (!tracked.loaded || ActivityTracker.squaredDistance(snapshot.x, snapshot.y, snapshot.z, tracked.settleX, tracked.settleY, tracked.settleZ) > 0.5625) {
                tracked.settleX = snapshot.x;
                tracked.settleY = snapshot.y;
                tracked.settleZ = snapshot.z;
                tracked.settledAt = now;
            }
            tracked.player = snapshot;
            tracked.at = now;
            tracked.loaded = true;
            for (ReturnSpot spot : tracked.visits) {
                if (!(ActivityTracker.squaredDistance(snapshot.x, snapshot.y, snapshot.z, spot.x, spot.y, spot.z) >= 4096.0)) continue;
                spot.departed = true;
            }
            if (now - tracked.settledAt < 1500L) continue;
            ActivityTracker.visit(tracked, now);
        }
        for (Map.Entry<UUID, PlayerVisitHistory> visitEntry : this.players.entrySet()) {
            if (sampledIds.contains(visitEntry.getKey())) continue;
            visitEntry.getValue().loaded = false;
        }
        this.activities.entrySet().removeIf(activityEntry -> now - activityEntry.getValue().at >= retention);
    }

    private static void visit(PlayerVisitHistory tracked, long now) {
        PlayerSnapshot position = tracked.player;
        for (ReturnSpot spot : tracked.visits) {
            if (!(ActivityTracker.squaredDistance(position.x, position.y, position.z, spot.x, spot.y, spot.z) <= 9.0)) continue;
            if (spot.departed && now - spot.at >= 10000L) {
                ++spot.count;
                spot.at = now;
                spot.x = position.x;
                spot.y = position.y;
                spot.z = position.z;
                spot.departed = false;
            }
            return;
        }
        if (tracked.visits.size() >= 8) {
            tracked.visits.remove(0);
        }
        ReturnSpot newSpot = new ReturnSpot();
        newSpot.x = position.x;
        newSpot.y = position.y;
        newSpot.z = position.z;
        newSpot.at = now;
        newSpot.count = 1;
        tracked.visits.add(newSpot);
    }

    public static String interactionSound(String soundId) {
        if (soundId == null) {
            return null;
        }
        if (soundId.startsWith("minecraft:block.") && (soundId.endsWith("_door.open") || soundId.endsWith("_door.close") || soundId.endsWith("_trapdoor.open") || soundId.endsWith("_trapdoor.close") || soundId.endsWith("fence_gate.open") || soundId.endsWith("fence_gate.close"))) {
            return "Door or gate interaction";
        }
        return switch (soundId) {
            case "minecraft:block.chest.open", "minecraft:block.chest.close", "minecraft:block.trapped_chest.open", "minecraft:block.trapped_chest.close" -> "Chest interaction";
            case "minecraft:block.ender_chest.open", "minecraft:block.ender_chest.close" -> "Ender chest interaction";
            case "minecraft:block.shulker_box.open", "minecraft:block.shulker_box.close" -> "Shulker interaction";
            case "minecraft:block.barrel.open", "minecraft:block.barrel.close" -> "Barrel interaction";
            case "minecraft:block.anvil.use" -> "Anvil use";
            default -> null;
        };
    }

    public static String workstationSound(String soundId) {
        if (soundId == null) {
            return null;
        }
        return switch (soundId) {
            case "minecraft:block.grindstone.use" -> "Grindstone use";
            case "minecraft:block.smithing_table.use" -> "Smithing table use";
            case "minecraft:block.enchantment_table.use" -> "Enchanting table use";
            case "minecraft:block.brewing_stand.brew" -> "Brewing activity";
            case "minecraft:item.axe.strip", "minecraft:item.axe.scrape", "minecraft:item.axe.wax_off" -> "Axe use";
            case "minecraft:item.shovel.flatten" -> "Shovel use";
            case "minecraft:item.hoe.till" -> "Hoe use";
            default -> null;
        };
    }

    public static String movementSound(String soundId) {
        if (soundId == null) {
            return null;
        }
        if (soundId.startsWith("minecraft:block.") && (soundId.endsWith(".step") || soundId.endsWith(".fall"))) {
            return "Footstep or landing";
        }
        return switch (soundId) {
            case "minecraft:entity.player.swim", "minecraft:entity.generic.swim", "minecraft:entity.player.splash", "minecraft:entity.generic.splash" -> "Swimming or splash";
            default -> null;
        };
    }

    public static String projectile(String entityTypeId) {
        if (entityTypeId == null) {
            return null;
        }
        return switch (entityTypeId) {
            case "minecraft:ender_pearl" -> "Ender pearl flight";
            case "minecraft:fishing_bobber" -> "Fishing line";
            case "minecraft:experience_bottle" -> "Experience bottle flight";
            case "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion" -> "Potion flight";
            case "minecraft:firework_rocket" -> "Firework flight";
            default -> null;
        };
    }

    public static String storageEvent(String blockId, int blockEventType, int viewerCount) {
        if (blockId == null || blockEventType != 1 || viewerCount <= 0) {
            return null;
        }
        return switch (blockId) {
            case "minecraft:chest", "minecraft:trapped_chest" -> "Chest viewer update";
            case "minecraft:ender_chest" -> "Ender chest viewer update";
            default -> blockId.startsWith("minecraft:") && (blockId.equals("minecraft:shulker_box") || blockId.endsWith("_shulker_box")) ? "Shulker viewer update" : null;
        };
    }

    public void activity(long now, String label, double x, double y, double z) {
        this.activity(now, ClueCategory.INTERACTION, label, x, y, z, "Received event location; actor and home are unconfirmed");
    }

    public void activity(long now, ClueCategory category, String label, double x, double y, double z, String evidence) {
        if (category == null || label == null || label.isBlank() || label.length() > 100 || evidence == null || evidence.isBlank() || evidence.length() > 180 || !ActivityTracker.valid(x, y, z)) {
            return;
        }
        int blockZ = ActivityTracker.floorToBlock(z);
        int blockY = ActivityTracker.floorToBlock(y);
        int blockX = ActivityTracker.floorToBlock(x);
        String labelText = label;
        String categoryName = String.valueOf((Object)category);
        String dedupKey = categoryName + ":" + labelText + ":" + blockX + ":" + blockY + ":" + blockZ;
        this.activities.remove(dedupKey);
        ActivityTracker.evictOldest(this.activities, 256);
        this.activities.put(dedupKey, new ActivityMarker(MarkerKind.ACTIVITY, label, x, y, z, now, false, 0, evidence, category));
    }

    public List<ActivityMarker> markers(long now, long retentionMillis, boolean showPlayers, boolean showActivity, boolean showReturnPoints, int minVisits, int maxMarkers, double viewerX, double viewerY, double viewerZ) {
        return this.markers(now, retentionMillis, showPlayers, showActivity, showReturnPoints, minVisits, maxMarkers, viewerX, viewerY, viewerZ, EnumSet.allOf(ClueCategory.class));
    }

    public List<ActivityMarker> markers(long now, long retentionMillis, boolean showPlayers, boolean showActivity, boolean showReturnPoints, int minVisits, int maxMarkers, double viewerX, double viewerY, double viewerZ, Set<ClueCategory> enabledCategories) {
        ArrayList<ActivityMarker> result = new ArrayList<ActivityMarker>();
        long retention = Math.max(1000L, retentionMillis);
        for (PlayerVisitHistory tracked : this.players.values()) {
            PlayerSnapshot snapshot = tracked.player;
            if (snapshot == null || now - tracked.at >= retention) continue;
            if (showPlayers) {
                result.add(new ActivityMarker(MarkerKind.PLAYER, snapshot.name, snapshot.x, snapshot.y, snapshot.z, tracked.at, tracked.loaded, 0, tracked.loaded ? "Received player position" : "Last received player position"));
            }
            if (!showReturnPoints) continue;
            for (ReturnSpot spot : tracked.visits) {
                if (spot.count < Math.max(2, minVisits) || now - spot.at >= retention) continue;
                result.add(new ActivityMarker(MarkerKind.RETURN_POINT, snapshot.name, spot.x, spot.y, spot.z, spot.at, false, spot.count, "Repeated settled visits; a home is not confirmed"));
            }
        }
        if (showActivity) {
            for (ActivityMarker activityMarker : this.activities.values()) {
                if (now - activityMarker.at >= retention || !enabledCategories.contains((Object)activityMarker.method)) continue;
                result.add(activityMarker);
            }
        }
        result.sort(Comparator.comparingInt((ActivityMarker marker) -> marker.kind == MarkerKind.PLAYER ? 0 : (marker.kind == MarkerKind.RETURN_POINT ? 1 : 2)).thenComparingDouble(marker -> ActivityTracker.squaredDistance(marker.x, marker.y, marker.z, viewerX, viewerY, viewerZ)).thenComparing(Comparator.comparingLong(ActivityMarker::at).reversed()));
        return List.copyOf(result.subList(0, Math.min(Math.max(1, Math.min(64, maxMarkers)), result.size())));
    }

    public static String coordinates(ActivityMarker marker) {
        int blockZ = ActivityTracker.floorToBlock(marker.z);
        int blockY = ActivityTracker.floorToBlock(marker.y);
        int blockX = ActivityTracker.floorToBlock(marker.x);
        return blockX + ", " + blockY + ", " + blockZ;
    }

    public static String age(long now, long since) {
        String ageText;
        long elapsedSeconds = Math.max(0L, now - since) / 1000L;
        if (elapsedSeconds < 60L) {
            long shownSeconds = elapsedSeconds;
            ageText = shownSeconds + "s ago";
        } else if (elapsedSeconds < 3600L) {
            long minutes = elapsedSeconds / 60L;
            ageText = minutes + "m ago";
        } else {
            long hours = elapsedSeconds / 3600L;
            ageText = hours + "h ago";
        }
        return ageText;
    }

    public String report(long now) {
        StringBuilder text = new StringBuilder("Activity v4\nReceived players: ").append(this.players.size()).append("\nInteraction locations: ").append(this.activities.size()).append('\n');
        EnumMap<ClueCategory, Integer> clueCounts = new EnumMap<ClueCategory, Integer>(ClueCategory.class);
        for (ActivityMarker activityMarker : this.activities.values()) {
            clueCounts.merge(activityMarker.method, 1, Integer::sum);
        }
        for (ClueCategory category : ClueCategory.values()) {
            text.append(category.label).append(" clues: ").append(clueCounts.getOrDefault((Object)category, 0)).append('\n');
        }
        for (PlayerVisitHistory tracked : this.players.values()) {
            if (tracked.player == null) continue;
            PlayerSnapshot snapshot = tracked.player;
            text.append(snapshot.name).append(" | ").append(ActivityTracker.floorToBlock(snapshot.x)).append(' ').append(ActivityTracker.floorToBlock(snapshot.y)).append(' ').append(ActivityTracker.floorToBlock(snapshot.z)).append(" | ").append(tracked.loaded ? "received/loaded" : "last received").append(" | ").append(ActivityTracker.age(now, tracked.at)).append('\n');
        }
        text.append("Recent activity (up to 64 stored locations):\n");
        this.activities.values().stream().sorted(Comparator.comparingLong(ActivityMarker::at).reversed()).limit(64L).forEach(marker -> text.append(marker.method.label).append(" | ").append(marker.name).append(" | ").append(ActivityTracker.coordinates(marker)).append(" | ").append(ActivityTracker.age(now, marker.at)).append(" | ").append(marker.evidence).append('\n'));
        return text.append("Entity-age areas remain estimates. Event positions do not identify their actor.\n").append("Repeated locations are observed visits, not server /home records.\n").toString();
    }

    private static int floorToBlock(double coordinate) {
        return (int)Math.floor(coordinate);
    }

    private static double squaredDistance(double firstX, double firstY, double firstZ, double secondX, double secondY, double secondZ) {
        double deltaX = firstX - secondX;
        double deltaY = firstY - secondY;
        double deltaZ = firstZ - secondZ;
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
    }

    private static boolean valid(double x, double y, double z) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && Math.abs(x) <= 3.0E7 && Math.abs(z) <= 3.0E7 && Math.abs(y) <= 2.0E7;
    }

    private static <K, V> void evictOldest(LinkedHashMap<K, V> map, int capacity) {
        while (map.size() >= capacity) {
            map.remove(map.keySet().iterator().next());
        }
    }

    public record PlayerSnapshot(UUID id, String name, double x, double y, double z) {
    }

    private static final class PlayerVisitHistory {
        PlayerSnapshot player;
        long at;
        long settledAt;
        double settleX;
        double settleY;
        double settleZ;
        boolean loaded;
        final List<ReturnSpot> visits = new ArrayList<ReturnSpot>();

        private PlayerVisitHistory() {
        }
    }

    private static final class ReturnSpot {
        double x;
        double y;
        double z;
        long at;
        int count;
        boolean departed;

        private ReturnSpot() {
        }
    }

    public static enum ClueCategory {
        INTERACTION("Interaction"),
        WORKSTATION("Tools and workstations"),
        MOVEMENT("Movement"),
        PROJECTILE("Projectiles"),
        STORAGE("Storage events"),
        PLAYER_EFFECT("Player effects");

        public final String label;

        private ClueCategory(String displayLabel) {
            this.label = displayLabel;
        }
    }

    public record ActivityMarker(MarkerKind kind, String name, double x, double y, double z, long at, boolean loaded, int visits, String evidence, ClueCategory method) {
        public ActivityMarker(MarkerKind markerKind, String markerName, double markerX, double markerY, double markerZ, long seenAt, boolean isLoaded, int visitCount, String evidenceText) {
            this(markerKind, markerName, markerX, markerY, markerZ, seenAt, isLoaded, visitCount, evidenceText, ClueCategory.INTERACTION);
        }
    }

    public static enum MarkerKind {
        PLAYER,
        ACTIVITY,
        RETURN_POINT;

    }
}
