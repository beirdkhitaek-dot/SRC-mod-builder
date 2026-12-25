package dev.activityv4.finder.entityage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class EntityAgePinpointer {
    private static final int MAX_OBSERVATIONS = 8192;
    private static final int MAX_FIT_SAMPLES = 1024;
    private static final int MAX_VISITED_CHUNKS = 65536;
    private static final ThreadPoolExecutor FIT_EXECUTOR = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(1), fitTask -> {
        Thread worker = new Thread(fitTask, "Activity v4 pinpoint");
        worker.setDaemon(true);
        worker.setPriority(1);
        return worker;
    }, (rejectedTask, executor) -> {
        Runnable oldestQueued = executor.getQueue().poll();
        if (oldestQueued instanceof Future) {
            Future staleFuture = (Future)((Object)oldestQueued);
            staleFuture.cancel(false);
        }
        if (!executor.isShutdown()) {
            executor.execute(rejectedTask);
        } else if (rejectedTask instanceof Future) {
            Future droppedFuture = (Future)((Object)rejectedTask);
            droppedFuture.cancel(false);
        }
    });
    private final LinkedHashMap<Integer, EntitySighting> observations = new LinkedHashMap();
    private final LinkedHashSet<Long> visited = new LinkedHashSet();
    private List<PinpointCandidate> areas = List.of();
    private int activeAreaKey;
    private int lastChunkX = Integer.MIN_VALUE;
    private int lastChunkZ = Integer.MIN_VALUE;
    private boolean hasActiveArea;
    private long generation;
    private long revision;
    private long lastFitSubmittedAt;
    private long submittedSignature = Long.MIN_VALUE;
    private long solvedSignature = Long.MIN_VALUE;
    private Future<PinpointFitResult> pendingFit;
    private PinpointEstimate estimate;
    private EntityAgeEstimator.GuideTarget target;
    private long guideChosenAt;
    private int fallbackDirectionIndex;
    private PinpointView view;

    public void clear() {
        ++this.generation;
        if (this.pendingFit != null) {
            this.pendingFit.cancel(true);
        }
        this.pendingFit = null;
        this.observations.clear();
        this.visited.clear();
        this.areas = List.of();
        this.hasActiveArea = false;
        this.estimate = null;
        this.target = null;
        this.view = null;
        this.fallbackDirectionIndex = 0;
        ++this.revision;
        this.lastFitSubmittedAt = 0L;
        this.solvedSignature = Long.MIN_VALUE;
        this.submittedSignature = Long.MIN_VALUE;
        this.lastChunkZ = Integer.MIN_VALUE;
        this.lastChunkX = Integer.MIN_VALUE;
    }

    public void observe(EntitySighting sighting) {
        if (sighting == null || sighting.id <= 0 || sighting.id >= 1500000000 || Math.abs((long)sighting.chunkX) > 1875000L || Math.abs((long)sighting.chunkZ) > 1875000L) {
            return;
        }
        if (this.observations.containsKey(sighting.id)) {
            return;
        }
        if (this.observations.size() == 8192) {
            this.observations.remove(this.observations.keySet().iterator().next());
        }
        this.observations.put(sighting.id, sighting);
        ++this.revision;
    }

    public void nextArea() {
        if (this.areas.isEmpty()) {
            return;
        }
        int nextIndex = 0;
        for (int index = 0; index < this.areas.size(); ++index) {
            if (this.areas.get(index).key != this.activeAreaKey) continue;
            nextIndex = index + 1;
            break;
        }
        this.selectArea(this.areas.get((nextIndex % this.areas.size())).key);
    }

    private void selectArea(int areaKey) {
        if (this.hasActiveArea && this.activeAreaKey == areaKey) {
            return;
        }
        ++this.generation;
        if (this.pendingFit != null) {
            this.pendingFit.cancel(true);
        }
        this.pendingFit = null;
        this.activeAreaKey = areaKey;
        this.hasActiveArea = true;
        this.estimate = null;
        this.target = null;
        this.view = null;
        this.lastFitSubmittedAt = 0L;
        this.solvedSignature = Long.MIN_VALUE;
        this.submittedSignature = Long.MIN_VALUE;
    }

    public PinpointView view() {
        return this.view;
    }

    public int observationCount() {
        return this.observations.size();
    }

    public int visitedCount() {
        return this.visited.size();
    }

    public boolean computing() {
        return this.pendingFit != null && !this.pendingFit.isDone();
    }

    private static int chunk(double blockCoordinate) {
        return (int)Math.floor(blockCoordinate / 16.0);
    }

    private static long pack(int chunkX, int chunkZ) {
        return (long)chunkX & 0xFFFFFFFFL | (long)chunkZ << 32;
    }

    /*
     * The decompiler could not structure this method; it was rewritten by hand from the bytecode.
     */
    public PinpointView tick(long now, double playerX, double playerZ, float playerYaw, List<PinpointCandidate> candidateAreas) {
        if (!Double.isFinite(playerX) || !Double.isFinite(playerZ) || Math.abs(playerX) > 3.0E7 || Math.abs(playerZ) > 3.0E7) {
            this.view = null;
            return null;
        }
        int playerChunkX = EntityAgePinpointer.chunk(playerX);
        int playerChunkZ = EntityAgePinpointer.chunk(playerZ);
        if (playerChunkX != this.lastChunkX || playerChunkZ != this.lastChunkZ) {
            for (int offsetX = -6; offsetX <= 6; ++offsetX) {
                for (int offsetZ = -6; offsetZ <= 6; ++offsetZ) {
                    this.visited.add(EntityAgePinpointer.pack(playerChunkX + offsetX, playerChunkZ + offsetZ));
                }
            }
            while (this.visited.size() > 65536) {
                this.visited.remove(this.visited.iterator().next());
            }
            this.lastChunkX = playerChunkX;
            this.lastChunkZ = playerChunkZ;
        }
        this.areas = candidateAreas.stream().filter(area -> area != null && Double.isFinite(area.x) && Double.isFinite(area.z) && !area.signs.isEmpty()).limit(32L).toList();
        if (this.areas.isEmpty()) {
            if (this.hasActiveArea) {
                ++this.generation;
                if (this.pendingFit != null) {
                    this.pendingFit.cancel(true);
                }
                this.pendingFit = null;
            }
            this.hasActiveArea = false;
            this.estimate = null;
            this.target = null;
            this.view = null;
            return null;
        }
        PinpointCandidate activeArea = this.hasActiveArea ? this.areas.stream().filter(candidate -> candidate.key == this.activeAreaKey).findFirst().orElse(null) : null;
        if (activeArea == null) {
            activeArea = this.areas.stream().min(Comparator.comparingDouble(area -> Math.hypot(area.x - playerX, area.z - playerZ))).orElseThrow();
            this.selectArea(activeArea.key);
        }
        long signature = this.revision * 31L + (long)activeArea.key;
        for (EntitySighting sign : activeArea.signs) {
            signature = signature * 31L + (long)sign.id;
        }
        if (this.pendingFit != null && this.pendingFit.isDone()) {
            try {
                PinpointFitResult fitResult = this.pendingFit.get();
                if (fitResult.epoch == this.generation && fitResult.key == this.activeAreaKey) {
                    this.estimate = fitResult.estimate;
                    this.solvedSignature = fitResult.signature;
                }
            }
            catch (CancellationException | ExecutionException fitFailure) {
                this.submittedSignature = Long.MIN_VALUE;
            }
            catch (InterruptedException interruption) {
                Thread.currentThread().interrupt();
            }
            this.pendingFit = null;
        }
        if (this.pendingFit == null && signature != this.solvedSignature && signature != this.submittedSignature && now - this.lastFitSubmittedAt >= 1000L) {
            long jobGeneration = this.generation;
            long jobSignature = signature;
            int jobAreaKey = this.activeAreaKey;
            List<EntitySighting> jobSightings = this.snapshot(activeArea);
            long newestSeenAt = activeArea.newestAt;
            for (EntitySighting jobSighting : jobSightings) {
                newestSeenAt = Math.max(newestSeenAt, jobSighting.at);
            }
            long jobEvidenceAt = newestSeenAt;
            this.lastFitSubmittedAt = now;
            this.submittedSignature = signature;
            this.pendingFit = FIT_EXECUTOR.submit(() -> new PinpointFitResult(jobGeneration, jobAreaKey, jobSignature, EntityAgePinpointer.fit(jobSightings, jobEvidenceAt)));
        }
        boolean isNarrowed = this.estimate != null && this.estimate.narrowed && !this.estimate.limited;
        double centreX = isNarrowed ? (double)this.estimate.chunkX * 16.0 + 8.0 : activeArea.x;
        double centreZ = isNarrowed ? (double)this.estimate.chunkZ * 16.0 + 8.0 : activeArea.z;
        int searchChunkX = this.estimate != null && this.estimate.chunks >= 6 ? this.estimate.secondaryX : EntityAgePinpointer.chunk(activeArea.x);
        int searchChunkZ = this.estimate != null && this.estimate.chunks >= 6 ? this.estimate.secondaryZ : EntityAgePinpointer.chunk(activeArea.z);
        double ringRadius = isNarrowed ? Math.sqrt(2.0) * 24.0 : Math.clamp((double)(activeArea.radiusChunks + 4) * 16.0, 64.0, 256.0);
        if (isNarrowed) {
            this.target = null;
        } else {
            boolean reachedGuide = this.target != null && Math.max(Math.abs(this.target.chunkX() - playerChunkX), Math.abs(this.target.chunkZ() - playerChunkZ)) <= 1;
            boolean guideAlreadyCovered = this.target != null && EntityAgeEstimator.countUnobservedChunks(searchChunkX, searchChunkZ, this.target.chunkX(), this.target.chunkZ(), this.visited::contains) < 3;
            if (this.target == null || reachedGuide || guideAlreadyCovered || now - this.guideChosenAt >= 30000L) {
                this.target = EntityAgeEstimator.chooseUnobservedGuideChunk(searchChunkX, searchChunkZ, playerChunkX, playerChunkZ, this.visited::contains);
                this.guideChosenAt = now;
                if (this.target == null) {
                    int fallbackReach = Math.clamp((long)(activeArea.radiusChunks + 3), 6, 13);
                    int[][] cardinalOffsets = new int[][]{{fallbackReach, 0}, {0, fallbackReach}, {-fallbackReach, 0}, {0, -fallbackReach}};
                    int[] fallbackOffset = cardinalOffsets[Math.floorMod(this.fallbackDirectionIndex++, cardinalOffsets.length)];
                    this.target = new EntityAgeEstimator.GuideTarget(searchChunkX + fallbackOffset[0], searchChunkZ + fallbackOffset[1], 0, 0);
                }
            }
        }
        int unvisitedCount = 0;
        for (int gridX = -10; gridX <= 10; ++gridX) {
            for (int gridZ = -10; gridZ <= 10; ++gridZ) {
                if (this.visited.contains(EntityAgePinpointer.pack(searchChunkX + gridX, searchChunkZ + gridZ))) continue;
                ++unvisitedCount;
            }
        }
        double coverage = 1.0 - Math.clamp((double)unvisitedCount / 441.0, 0.0, 1.0);
        int distinctChunks = this.estimate == null ? (int)activeArea.signs.stream().map(sighting -> EntityAgePinpointer.pack(sighting.chunkX, sighting.chunkZ)).distinct().count() : this.estimate.chunks;
        int progress = this.estimate == null ? Math.min(29, distinctChunks * 5) : this.estimate.progress;
        String status = isNarrowed ? "Narrowed to 3\u00d73 chunks" : (this.estimate != null && this.estimate.limited ? "Sample limit \u00b7 keep investigating" : (distinctChunks < 10 ? "Need more distinct chunks" : (this.estimate != null && this.estimate.boundary ? "Need the other side" : "Refining the search area")));
        long evidenceAt = this.estimate == null ? activeArea.newestAt : this.estimate.evidenceAt;
        String instruction = isNarrowed ? "Search the highlighted region \u00b7 Y unknown" : (now - evidenceAt > 15000L ? "No fresh entities \u00b7 move nearer the ground" : (this.target != null ? "Follow the arrow for new observations" : "Route covered \u00b7 need a clearer signal"));
        this.view = new PinpointView(activeArea.number, centreX, centreZ, ringRadius, this.target == null ? centreX : (double)this.target.chunkX() * 16.0 + 8.0, this.target == null ? centreZ : (double)this.target.chunkZ() * 16.0 + 8.0, this.target != null, playerX, playerZ, playerYaw, progress, distinctChunks, this.estimate == null ? Double.NaN : this.estimate.correlation, isNarrowed, this.estimate != null && this.estimate.broad, coverage, status, instruction, evidenceAt, this.computing());
        return this.view;
    }

    private List<EntitySighting> snapshot(PinpointCandidate area) {
        LinkedHashMap<Integer, EntitySighting> sightingsById = new LinkedHashMap<Integer, EntitySighting>();
        for (EntitySighting areaSign : area.signs) {
            sightingsById.putIfAbsent(areaSign.id, areaSign);
        }
        int[] sortedSignIds = sightingsById.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
        int areaChunkX = EntityAgePinpointer.chunk(area.x);
        int areaChunkZ = EntityAgePinpointer.chunk(area.z);
        for (EntitySighting observed : this.observations.values()) {
            int insertionPoint;
            int searchResult;
            if (sightingsById.containsKey(observed.id) || Math.max(Math.abs(observed.chunkX - areaChunkX), Math.abs(observed.chunkZ - areaChunkZ)) > 26 || (searchResult = Arrays.binarySearch(sortedSignIds, observed.id)) >= 0 || ((insertionPoint = -searchResult - 1) >= sortedSignIds.length || (long)sortedSignIds[insertionPoint] - (long)observed.id >= 5000L) && (insertionPoint <= 0 || (long)observed.id - (long)sortedSignIds[insertionPoint - 1] >= 5000L)) continue;
            sightingsById.put(observed.id, observed);
        }
        return List.copyOf(sightingsById.values());
    }

    public static PinpointEstimate fit(List<EntitySighting> sightings, long evidenceAt) {
        List<EntitySighting> usableSightings = AgeClusterSelector.select(sightings);
        boolean isSampleLimited = usableSightings.size() > 1024;
        List<EntitySighting> fitSightings = usableSightings;
        if (isSampleLimited) {
            ArrayList<EntitySighting> thinnedSightings = new ArrayList<EntitySighting>();
            for (int index = 0; index < 1024; ++index) {
                thinnedSightings.add(usableSightings.get((int)((long)index * (long)usableSightings.size() / 1024L)));
            }
            fitSightings = thinnedSightings;
        }
        int sampleCount = fitSightings.size();
        int[] entityIds = new int[sampleCount];
        int[] chunkXs = new int[sampleCount];
        int[] chunkZs = new int[sampleCount];
        for (int sampleIndex = 0; sampleIndex < sampleCount; ++sampleIndex) {
            EntitySighting sample = fitSightings.get(sampleIndex);
            entityIds[sampleIndex] = sample.id;
            chunkXs[sampleIndex] = sample.chunkX;
            chunkZs[sampleIndex] = sample.chunkZ;
        }
        EntityAgeEstimator.AgeEstimate solution = AgeClusterSelector.validate(entityIds, chunkXs, chunkZs, sampleCount);
        if (solution == null) {
            return null;
        }
        return new PinpointEstimate(solution.centreChunkX, solution.centreChunkZ, solution.secondaryChunkX, solution.secondaryChunkZ, solution.rankCorrelation, solution.peakRadiusChunks, solution.peakAtBoundary, solution.uniqueChunkCount, solution.pinpointed && !isSampleLimited, solution.broadMatch, solution.minChunkX, solution.minChunkZ, solution.maxChunkX, solution.maxChunkZ, isSampleLimited ? Math.min(85, solution.heuristicProgressPercent()) : solution.heuristicProgressPercent(), solution.nextEvidenceNeeded(), isSampleLimited, evidenceAt);
    }

    public String report() {
        StringBuilder text = new StringBuilder("\nEntity-age pinpoint\nObservations: ").append(this.observations.size()).append("; visited chunks: ").append(this.visited.size()).append("; computing: ").append(this.computing()).append('\n');
        if (this.view != null) {
            text.append(String.format(Locale.ROOT, "Find %d X/Z %.1f, %.1f; progress %d%% (heuristic); %d chunks; rank %.3f; narrowed %s; evidence %d; Y unknown\n", this.view.findNumber, this.view.centreX, this.view.centreZ, this.view.progress, this.view.chunks, this.view.correlation, this.view.narrowed, this.view.evidenceAt));
        }
        return text.append("Pinpoint labels describe an estimated 3\u00d73-chunk region, not an exact player block or a measured probability.\n").toString();
    }

    public record PinpointEstimate(int chunkX, int chunkZ, int secondaryX, int secondaryZ, double correlation, int radiusChunks, boolean boundary, int chunks, boolean narrowed, boolean broad, int minX, int minZ, int maxX, int maxZ, int progress, String needed, boolean limited, long evidenceAt) {
    }

    public record PinpointView(int findNumber, double centreX, double centreZ, double ringRadius, double guideX, double guideZ, boolean hasGuide, double observerX, double observerZ, float yaw, int progress, int chunks, double correlation, boolean narrowed, boolean broad, double coverage, String status, String instruction, long evidenceAt, boolean computing) {
    }

    public record EntitySighting(int id, int chunkX, int chunkZ, long at) {
    }

    public record PinpointCandidate(int key, int number, double x, double z, int radiusChunks, long newestAt, List<EntitySighting> signs) {
        public PinpointCandidate(int key, int number, double x, double z, int radiusChunks, long newestAt, List<EntitySighting> signs) {
            List<EntitySighting> signsCopy = List.copyOf(signs);
            this.key = key;
            this.number = number;
            this.x = x;
            this.z = z;
            this.radiusChunks = radiusChunks;
            this.newestAt = newestAt;
            this.signs = signsCopy;
        }
    }

    private record PinpointFitResult(long epoch, int key, long signature, PinpointEstimate estimate) {
    }
}
