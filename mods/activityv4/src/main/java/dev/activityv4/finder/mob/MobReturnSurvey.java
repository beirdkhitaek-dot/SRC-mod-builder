package dev.activityv4.finder.mob;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MobReturnSurvey {
    private static final int MAX_TRACKED_MOBS = 128;
    private static final int MAX_CANDIDATE_CHUNKS = 1024;
    private static final int MAX_STORED_CHECKS = 16;
    private final Map<UUID, MobSample> baselineMobs = new LinkedHashMap<UUID, MobSample>();
    private final Set<UUID> seenWhileAway = new HashSet<UUID>();
    private final Set<UUID> comparedOnReturn = new HashSet<UUID>();
    private final List<MobSample> moved = new ArrayList<MobSample>();
    private final List<CompletedCheck> checks = new ArrayList<CompletedCheck>();
    private List<CandidateChunk> candidateChunks = List.of();
    private List<ChunkSupport> rankedChunks = List.of();
    private SurveySettings settings;
    private SurveyPhase currentPhase = SurveyPhase.IDLE;
    private double originX;
    private double originZ;
    private double requiredDistance;
    private double lastPlayerX;
    private double lastPlayerZ;
    private long startedAt;
    private long awayStartedAt;
    private long returnStartedAt;
    private long lastTickAt;
    private long measuredAwayMillis;
    private boolean hasLastPosition;
    private int matched;
    private int direction;
    private String detail = "Start a mob survey near a possible area";

    public void clear() {
        this.currentPhase = SurveyPhase.IDLE;
        this.baselineMobs.clear();
        this.seenWhileAway.clear();
        this.comparedOnReturn.clear();
        this.moved.clear();
        this.checks.clear();
        this.candidateChunks = List.of();
        this.rankedChunks = List.of();
        this.hasLastPosition = false;
        this.settings = null;
        this.detail = "Start a mob survey near a possible area";
    }

    public void start(long now, double playerX, double playerZ, Collection<CandidateChunk> requestedChunks, SurveySettings requestedSettings) {
        boolean isRepeatSurvey;
        if (!MobReturnSurvey.valid(playerX, 0.0, playerZ) || requestedSettings == null) {
            return;
        }
        isRepeatSurvey = this.settings != null && this.settings.equals(requestedSettings) && Math.hypot(playerX - this.originX, playerZ - this.originZ) <= 16.0;
        if (!isRepeatSurvey) {
            this.clear();
        }
        if (!isRepeatSurvey || this.candidateChunks.isEmpty()) {
            this.originX = playerX;
            this.originZ = playerZ;
            this.candidateChunks = requestedChunks.stream().filter(cell -> cell != null && Math.abs((long)cell.x) <= 1875000L && Math.abs((long)cell.z) <= 1875000L).distinct().limit(1024L).toList();
            if (this.candidateChunks.isEmpty()) {
                ArrayList<CandidateChunk> generatedChunks = new ArrayList<CandidateChunk>();
                int centerChunkX = MobReturnSurvey.chunk(playerX);
                int centerChunkZ = MobReturnSurvey.chunk(playerZ);
                int radiusInChunks = Math.max(1, requestedSettings.radius / 16);
                for (int offsetX = -radiusInChunks; offsetX <= radiusInChunks; ++offsetX) {
                    for (int offsetZ = -radiusInChunks; offsetZ <= radiusInChunks; ++offsetZ) {
                        generatedChunks.add(new CandidateChunk(centerChunkX + offsetX, centerChunkZ + offsetZ));
                    }
                }
                this.candidateChunks = List.copyOf(generatedChunks);
            }
        }
        this.settings = requestedSettings;
        this.requiredDistance = Math.sqrt(2.0) * ((double)requestedSettings.radius + (double)(requestedSettings.simulationChunks + 3) * 16.0);
        this.baselineMobs.clear();
        this.seenWhileAway.clear();
        this.comparedOnReturn.clear();
        this.moved.clear();
        this.matched = 0;
        this.measuredAwayMillis = 0L;
        this.returnStartedAt = 0L;
        this.awayStartedAt = 0L;
        this.startedAt = this.lastTickAt = now;
        this.hasLastPosition = false;
        this.currentPhase = SurveyPhase.BASELINE;
        this.detail = "Collecting received mobs for 3 seconds";
    }

    public void tick(long now, double playerX, double playerZ, Collection<MobSample> receivedMobs) {
        if (this.currentPhase == SurveyPhase.IDLE || this.currentPhase == SurveyPhase.COMPLETE) {
            return;
        }
        if (!MobReturnSurvey.valid(playerX, 0.0, playerZ)) {
            this.cancel("Survey stopped after invalid coordinates");
            return;
        }
        if (now < this.lastTickAt || now - this.lastTickAt > 15000L || now - this.startedAt > 900000L || this.hasLastPosition && Math.hypot(playerX - this.lastPlayerX, playerZ - this.lastPlayerZ) > 96.0) {
            this.cancel("Survey stopped after a teleport, long gap or timeout");
            return;
        }
        this.lastPlayerX = playerX;
        this.lastPlayerZ = playerZ;
        this.hasLastPosition = true;
        this.lastTickAt = now;
        LinkedHashMap<UUID, MobSample> mobsById = new LinkedHashMap<UUID, MobSample>();
        for (MobSample mob : receivedMobs) {
            if (mobsById.size() >= 128) break;
            if (mob == null || mob.id == null || !MobReturnSurvey.valid(mob.x, mob.y, mob.z)) continue;
            mobsById.putIfAbsent(mob.id, mob);
        }
        double distanceFromOrigin = Math.hypot(playerX - this.originX, playerZ - this.originZ);
        switch (this.currentPhase.ordinal()) {
            case 1: {
                for (MobSample nearbyMob : mobsById.values()) {
                    if (!this.baselineMobs.containsKey(nearbyMob.id) && this.baselineMobs.size() >= 128 || !(Math.hypot(nearbyMob.x - this.originX, nearbyMob.z - this.originZ) <= (double)this.settings.radius)) continue;
                    this.baselineMobs.put(nearbyMob.id, nearbyMob);
                }
                if (now - this.startedAt >= 3000L && this.baselineMobs.size() >= 2) {
                    this.currentPhase = SurveyPhase.LEAVE;
                    this.detail = "Leave the assumed-range circle";
                    break;
                }
                if (now - this.startedAt < 30000L) break;
                this.cancel("Need at least two received mobs near the centre");
                break;
            }
            case 2: {
                for (MobSample updatedMob : mobsById.values()) {
                    if (!this.baselineMobs.containsKey(updatedMob.id)) continue;
                    this.baselineMobs.put(updatedMob.id, updatedMob);
                }
                this.baselineMobs.values().removeIf(trackedMob -> Math.hypot(trackedMob.x - this.originX, trackedMob.z - this.originZ) > (double)this.settings.radius);
                if (!(distanceFromOrigin > this.requiredDistance)) break;
                this.awayStartedAt = now;
                this.currentPhase = SurveyPhase.WAIT;
                this.direction = MobReturnSurvey.direction(playerX - this.originX, playerZ - this.originZ);
                this.seenWhileAway.clear();
                this.recordStillReceived(mobsById);
                this.detail = "Stay outside the assumed-range circle";
                break;
            }
            case 3: {
                this.recordStillReceived(mobsById);
                if (distanceFromOrigin <= this.requiredDistance) {
                    this.currentPhase = SurveyPhase.LEAVE;
                    this.awayStartedAt = 0L;
                    this.seenWhileAway.clear();
                    this.detail = "Away period interrupted; leave the circle again";
                    break;
                }
                if (now - this.awayStartedAt >= this.settings.awayMillis) {
                    this.measuredAwayMillis = now - this.awayStartedAt;
                    this.currentPhase = SurveyPhase.RETURN;
                    this.detail = "Return to the centre to compare the same mobs";
                    break;
                }
                long secondsLeft = Math.max(0L, (this.settings.awayMillis - (now - this.awayStartedAt) + 999L) / 1000L);
                this.detail = "Stay outside for " + secondsLeft + "s";
                break;
            }
            case 4: {
                for (MobSample returnedMob : mobsById.values()) {
                    double displacement;
                    MobSample baselineMob = this.baselineMobs.get(returnedMob.id);
                    if (baselineMob == null || this.seenWhileAway.contains(returnedMob.id) || !this.comparedOnReturn.add(returnedMob.id) || (displacement = Math.sqrt(Math.pow(returnedMob.x - baselineMob.x, 2.0) + Math.pow(returnedMob.y - baselineMob.y, 2.0) + Math.pow(returnedMob.z - baselineMob.z, 2.0))) > 64.0) continue;
                    ++this.matched;
                    if (this.returnStartedAt == 0L) {
                        this.returnStartedAt = now;
                    }
                    if (!(displacement >= this.settings.movementBlocks)) continue;
                    this.moved.add(baselineMob);
                }
                if (this.returnStartedAt == 0L && distanceFromOrigin <= (double)this.settings.radius) {
                    this.returnStartedAt = now;
                }
                if (this.returnStartedAt == 0L || now - this.returnStartedAt < 10000L) break;
                this.finishCheck();
                break;
            }
        }
    }

    private void recordStillReceived(Map<UUID, MobSample> receivedById) {
        for (UUID mobId : receivedById.keySet()) {
            if (!this.baselineMobs.containsKey(mobId)) continue;
            this.seenWhileAway.add(mobId);
        }
    }

    private void cancel(String reason) {
        this.currentPhase = SurveyPhase.COMPLETE;
        this.detail = reason;
    }

    private void finishCheck() {
        String computedDetail;
        CheckTally tally = new CheckTally(this.matched, this.moved.size(), this.measuredAwayMillis, this.direction);
        HashSet<CandidateChunk> supportedChunks = new HashSet<CandidateChunk>();
        if (tally.comparable()) {
            for (CandidateChunk cell : this.candidateChunks) {
                long nearbyMoverCount = this.moved.stream().filter(mover -> Math.abs(MobReturnSurvey.chunk(mover.x) - cell.x) <= this.settings.simulationChunks && Math.abs(MobReturnSurvey.chunk(mover.z) - cell.z) <= this.settings.simulationChunks).count();
                if (nearbyMoverCount < 2L) continue;
                supportedChunks.add(cell);
            }
        }
        if (this.checks.size() == 16) {
            this.checks.removeFirst();
        }
        this.checks.add(new CompletedCheck(tally, Set.copyOf(supportedChunks)));
        HashMap<CandidateChunk, Integer> supportCounts = new HashMap<CandidateChunk, Integer>();
        for (CompletedCheck check : this.checks) {
            for (CandidateChunk supportedCell : check.supported) {
                supportCounts.merge(supportedCell, 1, Integer::sum);
            }
        }
        this.rankedChunks = this.candidateChunks.stream().map(candidateCell -> new ChunkSupport(candidateCell, supportCounts.getOrDefault(candidateCell, 0))).sorted(Comparator.comparingInt(ChunkSupport::supportingChecks).reversed().thenComparingDouble(support -> Math.hypot((double)(support.cell.x * 16 + 8) - this.originX, (double)(support.cell.z * 16 + 8) - this.originZ))).toList();
        this.currentPhase = SurveyPhase.COMPLETE;
        if (this.matched < 2) {
            computedDetail = "Check inconclusive; fewer than two matching mobs";
        } else {
            int matchedCount = this.matched;
            int movedCount = this.moved.size();
            computedDetail = movedCount + "/" + matchedCount + " mobs moved across the gap; start again to repeat";
        }
        this.detail = computedDetail;
    }

    public SurveyPhase phase() {
        return this.currentPhase;
    }

    public boolean visible() {
        return this.currentPhase != SurveyPhase.IDLE;
    }

    public double centerX() {
        return this.originX;
    }

    public double centerZ() {
        return this.originZ;
    }

    public double departureRadius() {
        return this.requiredDistance;
    }

    public List<ChunkSupport> ranking() {
        return this.rankedChunks;
    }

    public List<MobSample> movedSamples() {
        return List.copyOf(this.moved);
    }

    public String status() {
        return this.detail;
    }

    public int suggestedDirection() {
        int[] directionCounts = new int[4];
        for (CompletedCheck check : this.checks) {
            if (!check.result.comparable()) continue;
            int directionIndex = check.result.direction;
            directionCounts[directionIndex] = directionCounts[directionIndex] + 1;
        }
        int leastTriedDirection = 0;
        for (int directionIndex = 1; directionIndex < 4; ++directionIndex) {
            if (directionCounts[directionIndex] >= directionCounts[leastTriedDirection]) continue;
            leastTriedDirection = directionIndex;
        }
        return leastTriedDirection;
    }

    public String summary() {
        long comparableCount = this.checks.stream().filter(check -> check.result.comparable()).count();
        long movementCount = this.checks.stream().filter(check -> check.result.comparable() && check.result.movement()).count();
        String simulationRange = String.valueOf(this.settings == null ? "?" : Integer.valueOf(this.settings.simulationChunks));
        int mobCount = this.baselineMobs.size();
        long comparableTotal = comparableCount;
        long movementTotal = movementCount;
        return "Movement on " + movementTotal + "/" + comparableTotal + " comparable checks; " + mobCount + " mobs; assumed range " + simulationRange + " chunks";
    }

    public String report() {
        StringBuilder text = new StringBuilder("\nMob return survey\n").append(this.status()).append('\n').append(this.summary()).append('\n').append("Movement is across an observation gap; player cause, exact home and Y remain unconfirmed.\n").append("Positions can change before departure or during return. Range is configured, not measured.\n").append("Mobs still received during the outside wait are excluded: ").append(this.seenWhileAway.size()).append('\n');
        if (this.settings != null) {
            text.append("Centre X/Z: ").append(this.originX).append(", ").append(this.originZ).append("\nDeparture radius: ").append(Math.round(this.requiredDistance)).append(" blocks\n");
        }
        for (int checkIndex = 0; checkIndex < this.checks.size(); ++checkIndex) {
            CheckTally tally = this.checks.get(checkIndex).result;
            text.append("Check ").append(checkIndex + 1).append(": ").append(tally.moved).append('/').append(tally.matched).append(" moved/matched, outside ").append(tally.awayMillis / 1000L).append("s, direction ").append(tally.direction).append('\n');
        }
        int topSupport = this.rankedChunks.isEmpty() ? 0 : this.rankedChunks.getFirst().supportingChecks;
        long tiedChunkCount = this.rankedChunks.stream().filter(support -> support.supportingChecks == topSupport).count();
        text.append("Highest support: ").append(topSupport).append(" independent checks, shared by ").append(tiedChunkCount).append(" candidate chunks\n");
        for (ChunkSupport candidate : this.rankedChunks.stream().filter(support -> support.supportingChecks > 0).limit(16L).toList()) {
            text.append("Candidate chunk ").append(candidate.cell.x).append(", ").append(candidate.cell.z).append(": ").append(candidate.supportingChecks).append(" supporting checks; Y unknown\n");
        }
        return text.toString();
    }

    private static int direction(double deltaX, double deltaZ) {
        return Math.abs(deltaX) >= Math.abs(deltaZ) ? (deltaX >= 0.0 ? 0 : 2) : (deltaZ >= 0.0 ? 1 : 3);
    }

    private static int chunk(double blockCoordinate) {
        return (int)Math.floor(blockCoordinate / 16.0);
    }

    private static boolean valid(double x, double y, double z) {
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && Math.abs(x) <= 3.0E7 && Math.abs(z) <= 3.0E7 && y >= -2048.0 && y <= 2048.0;
    }

    public static enum SurveyPhase {
        IDLE,
        BASELINE,
        LEAVE,
        WAIT,
        RETURN,
        COMPLETE;

    }

    public record SurveySettings(int simulationChunks, int radius, long awayMillis, double movementBlocks) {
        public SurveySettings(int simulationChunks, int radius, long awayMillis, double movementBlocks) {
            int clampedSimulationChunks = Math.clamp((long)simulationChunks, 3, 32);
            int clampedRadius = Math.clamp((long)radius, 16, 128);
            long clampedAwayMillis = Math.clamp(awayMillis, 10000, 180000);
            double clampedMovementBlocks = Double.isFinite(movementBlocks) ? Math.clamp(movementBlocks, 1.0, 16.0) : 3.0;
            this.simulationChunks = clampedSimulationChunks;
            this.radius = clampedRadius;
            this.awayMillis = clampedAwayMillis;
            this.movementBlocks = clampedMovementBlocks;
        }
    }

    public record CandidateChunk(int x, int z) {
    }

    public record MobSample(UUID id, double x, double y, double z) {
    }

    public record CheckTally(int matched, int moved, long awayMillis, int direction) {
        public boolean comparable() {
            return this.matched >= 2;
        }

        public boolean movement() {
            return this.moved >= 2;
        }
    }

    private record CompletedCheck(CheckTally result, Set<CandidateChunk> supported) {
    }

    public record ChunkSupport(CandidateChunk cell, int supportingChecks) {
    }
}
