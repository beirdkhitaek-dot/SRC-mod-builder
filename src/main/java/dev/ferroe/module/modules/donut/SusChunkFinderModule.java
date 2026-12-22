package dev.ferroe.module.modules.donut;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.render.SusChunkRenderer;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

public class SusChunkFinderModule extends Module {
    public final SliderSetting simulationDistance = addSetting(new SliderSetting(
            "Simulation Distance", "Chunk radius scanned around you", 8.0, 2.0, 32.0, 1.0));
    public final SliderSetting sensitivity = addSetting(new SliderSetting(
            "Sensitivity", "Detection strictness for plants and geodes (1-20, higher = fewer flags)",
            10.0, 1.0, 20.0, 1.0));
    public final SliderSetting opacity = addSetting(new SliderSetting(
            "Opacity", "Highlight strength", 220.0, 40.0, 255.0, 5.0));

    public final BooleanSetting amethyst = addSetting(new BooleanSetting(
            "Amethyst", "Geodes, buried ones, and geodes already broken into", true));
    public final BooleanSetting kelp = addSetting(new BooleanSetting("Kelp", "Fully grown kelp columns", true));
    public final BooleanSetting bamboo = addSetting(new BooleanSetting("Bamboo", "Max-height bamboo", true));
    public final BooleanSetting caveVines = addSetting(new BooleanSetting(
            "Cave Vines", "Long or berried cave vines — growth, not canopy", true));
    public final BooleanSetting vines = addSetting(new BooleanSetting(
            "Vines", "Long hanging vines. Jungle and swamp canopy trips this on its own", false));
    public final BooleanSetting cocoa = addSetting(new BooleanSetting(
            "Cocoa", "Grown cocoa means the chunk stayed loaded", true));
    public final BooleanSetting beeNest = addSetting(new BooleanSetting(
            "Bee Nest", "Crafted beehives in the chunk", true));
    public final BooleanSetting rotatedDeepslate = addSetting(new BooleanSetting(
            "Rotated Deepslate", "Buried deepslate off the Y axis", true));

    public static final double RENDER_Y = 60.0;

    public final SusChunkScanner scanner = new SusChunkScanner(this);

    public SusChunkFinderModule() {
        super("Sus Chunk Finder", "Finds suspicious chunks via natural block pattern analysis", Category.DONUT);
    }

    public void onServerBlockChange(int x, int y, int z) {
        if (!isEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        int px = mc.player.chunkPosition().x;
        int pz = mc.player.chunkPosition().z;
        if (Math.abs(chunkX - px) <= 1 && Math.abs(chunkZ - pz) <= 1) {
            return;
        }
        if (amethyst.get() && (y < SusChunkScanner.GEODE_MIN_Y || y > SusChunkScanner.GEODE_MAX_Y)) {
            return;
        }
        scanner.invalidateChunk(new ChunkPos(chunkX, chunkZ));
    }

    @Override
    protected void onEnable() {
        scanner.clear();
        SusChunkRenderer.reset();
        ServerLightCache.get().analysePending();
        scanner.kick();
    }

    @Override
    public void onTick() {
        scanner.tick();
    }

    @Override
    protected void onDisable() {
        scanner.clear();
        SusChunkRenderer.reset();
    }

    public static final class SusChunkScanner {
        private static final int CHUNKS_PER_TICK_BASE = 2;
        private static final int CHUNKS_PER_TICK_MAX = 6;
        public static final int RESCAN_TICKS = 400;
        /** Marks stay on the map well beyond the active scan radius so they do not blink away while flying. */
        private static final int HIT_KEEP_EXTRA_CHUNKS = 96;
        private static final int GEODE_VOTE_INTERVAL = 40;
        private static final int MAX_LIGHT_WAIT_ATTEMPTS = 3;
        private static final long INVALIDATE_COOLDOWN_MS = 3_000L;
        private static final int LIGHT5_MIN_HITS = 3;
        private static final int LIGHT5_SURFACE_Y = 50;
        private static final int MAX_GEODE_FLAGS_PER_GROUP = 3;
        private static final double GROWN_CLUSTER_RATIO = 0.66;
        private static final int MIN_GROWN_SAMPLE = 6;
        private static final int HIDDEN_GEODE_CELLS = 8;
        private static final int[][] AMETHYST_NEIGHBORS = {
                {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
        };
        static final int GEODE_MIN_Y = -58;
        static final int GEODE_MAX_Y = 30;
        private static final int MAX_CLUSTER_FLOOD = 128;

        private final SusChunkFinderModule module;
        public final Map<ChunkPos, ChunkHit> hits = new ConcurrentHashMap<>();
        public final Set<ChunkPos> scanned = ConcurrentHashMap.newKeySet();
        public final Set<ChunkPos> queued = ConcurrentHashMap.newKeySet();
        public final ArrayDeque<ChunkPos> scanQueue = new ArrayDeque<>();
        private final Map<ChunkPos, ChunkScanCache> scanCache = new ConcurrentHashMap<>();
        private final Map<Long, Long> invalidateCooldown = new ConcurrentHashMap<>();
        private final Set<Long> lightRescans = ConcurrentHashMap.newKeySet();
        private final ConcurrentHashMap<Long, Integer> lightWaitAttempts = new ConcurrentHashMap<>();
        public int rescanTimer;
        private ChunkPos lastCenter = null;

        public SusChunkScanner(SusChunkFinderModule module) {
            this.module = module;
            ServerLightCache.get().addDirtyListener(this.lightRescans::add);
        }

        public void clear() {
            hits.clear();
            scanned.clear();
            queued.clear();
            scanQueue.clear();
            scanCache.clear();
            invalidateCooldown.clear();
            lightRescans.clear();
            lightWaitAttempts.clear();
            rescanTimer = 0;
            lastCenter = null;
        }

        public void softReset() {
            clear();
        }

        public void invalidateChunk(ChunkPos pos) {
            long key = pos.toLong();
            long now = System.currentTimeMillis();
            Long next = this.invalidateCooldown.get(key);
            if (next != null && now < next) {
                return;
            }
            this.invalidateCooldown.put(key, now + INVALIDATE_COOLDOWN_MS);
            this.scanned.remove(pos);
            this.hits.remove(pos);
            this.scanCache.remove(pos);
            // Avoid O(n) ArrayDeque.remove — only enqueue if not already waiting.
            if (this.queued.add(pos)) {
                this.scanQueue.offerLast(pos);
            }
        }

        public void kick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                return;
            }
            enqueueChunks(mc);
        }

        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                return;
            }
            if (++this.rescanTimer >= RESCAN_TICKS) {
                this.cleanUpFarHits(mc);
                this.rescanTimer = 0;
            }
            this.enqueueChunks(mc);
            this.processLightRescans(mc);
            if (module.amethyst.get() && this.rescanTimer % 60 == 0) {
                ServerLightCache.get().analysePending();
            }
            if (module.amethyst.get() && this.rescanTimer % GEODE_VOTE_INTERVAL == 0) {
                this.applyGeodeVotes(mc);
            }
            int budget = this.chunksPerTick(mc);
            int attempts = 0;
            int attemptLimit = Math.max(budget * 8, 16);
            while (budget > 0 && attempts < attemptLimit) {
                ++attempts;
                ChunkPos pos = this.scanQueue.pollFirst();
                if (pos == null) {
                    break;
                }
                LevelChunk chunk = mc.level.getChunkSource().getChunk(pos.x, pos.z, false);
                if (chunk == null || chunk.isEmpty()) {
                    this.scanQueue.offerLast(pos);
                    continue;
                }
                this.queued.remove(pos);
                if (!this.scanned.add(pos)) {
                    continue;
                }
                --budget;
                ChunkScanCache cache = this.scanChunk(mc, chunk, pos);
                long chunkKey = pos.toLong();
                if (!this.hasGeodeHit(pos) && this.shouldWaitForLight(pos, cache)) {
                    int lightAttempts = this.lightWaitAttempts.merge(chunkKey, 1, Integer::sum);
                    if (lightAttempts < MAX_LIGHT_WAIT_ATTEMPTS) {
                        this.scanned.remove(pos);
                        this.lightRescans.add(chunkKey);
                    }
                } else {
                    this.lightWaitAttempts.remove(chunkKey);
                }
            }
        }

        private int chunksPerTick(Minecraft mc) {
            double speed = horizontalSpeed(mc);
            if (speed >= 1.4) {
                return CHUNKS_PER_TICK_MAX;
            }
            if (speed >= 0.85) {
                return 5;
            }
            if (speed >= 0.45) {
                return 4;
            }
            return CHUNKS_PER_TICK_BASE;
        }

        private static double horizontalSpeed(Minecraft mc) {
            if (mc.player == null) {
                return 0.0;
            }
            double vx = mc.player.getDeltaMovement().x;
            double vz = mc.player.getDeltaMovement().z;
            return Math.sqrt(vx * vx + vz * vz);
        }

        private int keepDistance(Minecraft mc, int scanDistance) {
            return scanDistance + HIT_KEEP_EXTRA_CHUNKS + (int) Math.min(48.0, horizontalSpeed(mc) * 24.0);
        }

        private boolean hasGeodeHit(ChunkPos pos) {
            ChunkHit hit = this.hits.get(pos);
            return hit != null && "geode".equals(hit.family());
        }

        private boolean shouldWaitForLight(ChunkPos chunkPos, ChunkScanCache cache) {
            if (!module.amethyst.get()) {
                return false;
            }
            if (ServerLightCache.get().hasChunkData(chunkPos.x, chunkPos.z)) {
                return false;
            }
            return cache.geodeCalcite >= 8 || cache.geodeAmethystLike >= 2;
        }

        private record GeodeCandidate(int chunkX, int chunkZ, double centerX, double centerZ, String reason) {
        }

        private record ChunkScanCache(int stripped, int harvested, int calcite, int geodeCalcite,
                                      int geodeAmethystLike, int growthScore,
                                      List<GeodeCandidate> geodeCandidates) {
        }

        private int[] scanYRange(Minecraft mc) {
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            if (module.kelp.get()) {
                minY = Math.min(minY, -64);
                maxY = Math.max(maxY, 72);
            }
            if (module.caveVines.get()) {
                minY = Math.min(minY, -64);
                maxY = Math.max(maxY, 128);
            }
            if (module.bamboo.get()) {
                minY = Math.min(minY, 50);
                maxY = Math.max(maxY, 200);
            }
            if (module.vines.get()) {
                minY = Math.min(minY, 40);
                maxY = Math.max(maxY, mc.level.getMaxY());
            }
            if (module.amethyst.get()) {
                minY = Math.min(minY, GEODE_MIN_Y);
                maxY = Math.max(maxY, GEODE_MAX_Y);
            }
            minY = Math.min(minY, 50);
            maxY = Math.max(maxY, 200);
            minY = Math.min(minY, 0);
            maxY = Math.max(maxY, 16);
            if (minY > maxY) {
                minY = GEODE_MIN_Y;
                maxY = GEODE_MAX_Y;
            }
            return new int[] {minY, maxY};
        }

        public void cleanUpFarHits(Minecraft mc) {
            if (mc.player == null) {
                return;
            }
            ChunkPos center = mc.player.chunkPosition();
            int scanDistance = Math.max(simDistance(), this.viewDist(mc)) + 4;
            int keepDistance = this.keepDistance(mc, scanDistance);
            this.hits.keySet().removeIf(p -> Math.abs(p.x - center.x) > keepDistance || Math.abs(p.z - center.z) > keepDistance);
            this.scanned.removeIf(p -> Math.abs(p.x - center.x) > scanDistance || Math.abs(p.z - center.z) > scanDistance);
            this.queued.removeIf(p -> Math.abs(p.x - center.x) > scanDistance || Math.abs(p.z - center.z) > scanDistance);
            this.scanQueue.removeIf(p -> Math.abs(p.x - center.x) > scanDistance || Math.abs(p.z - center.z) > scanDistance);
            this.scanCache.keySet().removeIf(p -> Math.abs(p.x - center.x) > scanDistance || Math.abs(p.z - center.z) > scanDistance);
        }

        public void enqueueChunks(Minecraft mc) {
            ChunkPos center = mc.player.chunkPosition();
            boolean moved = this.lastCenter == null
                    || this.lastCenter.x != center.x
                    || this.lastCenter.z != center.z;
            this.lastCenter = center;
            int radius = Math.min(simDistance(), this.viewDist(mc));
            double vx = mc.player.getDeltaMovement().x;
            double vz = mc.player.getDeltaMovement().z;
            for (int dist = 0; dist <= radius; ++dist) {
                for (int dx = -dist; dx <= dist; ++dx) {
                    for (int dz = -dist; dz <= dist; ++dz) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != dist) {
                            continue;
                        }
                        ChunkPos pos = new ChunkPos(center.x + dx, center.z + dz);
                        if (this.scanned.contains(pos) || !this.queued.add(pos)) {
                            continue;
                        }
                        if (moved && this.isAheadOfMovement(center, pos, vx, vz)) {
                            this.scanQueue.offerFirst(pos);
                        } else {
                            this.scanQueue.offerLast(pos);
                        }
                    }
                }
            }
            if (moved) {
                this.prioritizeLoadedNear(mc, center);
            }
        }

        private void prioritizeLoadedNear(Minecraft mc, ChunkPos center) {
            List<ChunkPos> loaded = new ArrayList<>();
            Iterator<ChunkPos> it = this.scanQueue.iterator();
            while (it.hasNext()) {
                ChunkPos pos = it.next();
                if (this.scanned.contains(pos)) {
                    continue;
                }
                LevelChunk chunk = mc.level.getChunkSource().getChunk(pos.x, pos.z, false);
                if (chunk != null && !chunk.isEmpty()) {
                    loaded.add(pos);
                    it.remove();
                }
            }
            loaded.sort(Comparator.comparingInt(pos ->
                    Math.max(Math.abs(pos.x - center.x), Math.abs(pos.z - center.z))));
            for (int i = loaded.size() - 1; i >= 0; --i) {
                this.scanQueue.addFirst(loaded.get(i));
            }
        }

        private boolean isAheadOfMovement(ChunkPos center, ChunkPos target, double vx, double vz) {
            if (vx * vx + vz * vz < 0.04) {
                return false;
            }
            double dx = target.x - center.x;
            double dz = target.z - center.z;
            return dx * vx + dz * vz > 0.0;
        }

        public ChunkScanCache scanChunk(Minecraft mc, LevelChunk chunk, ChunkPos chunkPos) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            BlockPos.MutableBlockPos amethystCursor = new BlockPos.MutableBlockPos();
            int originX = chunkPos.getMinBlockX();
            int originZ = chunkPos.getMinBlockZ();
            int[] yRange = this.scanYRange(mc);
            int scanMinY = yRange[0];
            int scanMaxY = yRange[1];
            int sens = module.sensitivity.getInt();
            int[] kelpRuns = module.kelp.get() ? new int[256] : null;
            int[] caveVineRuns = module.caveVines.get() ? new int[256] : null;
            int[] vineRuns = module.vines.get() ? new int[256] : null;
            int[] bambooRuns = module.bamboo.get() ? new int[256] : null;
            int cocoaCount = 0;
            int strippedFaces = 0;
            int harvestedClusters = 0;
            int calciteShell = 0;
            int geodeBandCalcite = 0;
            int geodeBandAmethystLike = 0;
            int kelpPlants = 0;
            int fullKelpPlants = 0;
            int maxAgeKelp = 0;
            int caveVineBerries = 0;
            int rotatedDeepslate = 0;
            int beehives = 0;
            for (int dx = 0; dx < 16; ++dx) {
                for (int dz = 0; dz < 16; ++dz) {
                    int column = dx * 16 + dz;
                    int kelpRun = 0;
                    int caveVineRun = 0;
                    int vineRun = 0;
                    int bambooRun = 0;
                    int kelpBest = 0;
                    int caveVineBest = 0;
                    int vineBest = 0;
                    int bambooBest = 0;
                    for (int y = scanMinY; y <= scanMaxY; ++y) {
                        cursor.set(originX + dx, y, originZ + dz);
                        BlockState state = chunk.getBlockState(cursor);
                        Block block = state.getBlock();
                        if (kelpRuns != null) {
                            if (block == Blocks.KELP || block == Blocks.KELP_PLANT) {
                                if (++kelpRun > kelpBest) {
                                    kelpBest = kelpRun;
                                }
                                if (block == Blocks.KELP && state.hasProperty(BlockStateProperties.AGE_25)
                                        && state.getValue(BlockStateProperties.AGE_25) >= 25) {
                                    ++maxAgeKelp;
                                }
                            } else {
                                if (kelpRun >= 6) {
                                    ++kelpPlants;
                                    if (state.getFluidState().isEmpty()) {
                                        ++fullKelpPlants;
                                    }
                                }
                                kelpRun = 0;
                            }
                        }
                        if (caveVineRuns != null) {
                            if (block == Blocks.CAVE_VINES || block == Blocks.CAVE_VINES_PLANT) {
                                if (++caveVineRun > caveVineBest) {
                                    caveVineBest = caveVineRun;
                                }
                                if (state.hasProperty(BlockStateProperties.BERRIES)
                                        && state.getValue(BlockStateProperties.BERRIES)) {
                                    ++caveVineBerries;
                                }
                            } else {
                                caveVineRun = 0;
                            }
                        }
                        if (vineRuns != null) {
                            if (block == Blocks.VINE) {
                                if (++vineRun > vineBest) {
                                    vineBest = vineRun;
                                }
                            } else {
                                vineRun = 0;
                            }
                        }
                        if (bambooRuns != null) {
                            if (block == Blocks.BAMBOO) {
                                if (++bambooRun > bambooBest) {
                                    bambooBest = bambooRun;
                                }
                            } else {
                                bambooRun = 0;
                            }
                        }
                        if (block == Blocks.COCOA) {
                            ++cocoaCount;
                        }
                        if (block == Blocks.BEEHIVE) {
                            ++beehives;
                        }
                        if (y >= 0 && y <= 16 && state.is(Blocks.DEEPSLATE)
                                && state.hasProperty(BlockStateProperties.AXIS)
                                && state.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y) {
                            ++rotatedDeepslate;
                        }
                        if (block == Blocks.AMETHYST_CLUSTER) {
                            ++harvestedClusters;
                        }
                        if (block == Blocks.CALCITE || block == Blocks.SMOOTH_BASALT) {
                            ++calciteShell;
                            if (y >= GEODE_MIN_Y && y <= GEODE_MAX_Y) {
                                ++geodeBandCalcite;
                            }
                        }
                        if (y >= GEODE_MIN_Y && y <= GEODE_MAX_Y && isAmethystLike(block)) {
                            ++geodeBandAmethystLike;
                        }
                        if (block == Blocks.BUDDING_AMETHYST && y >= GEODE_MIN_Y && y <= GEODE_MAX_Y) {
                            if (this.classifyBuddingAmethyst(mc, chunk, amethystCursor, originX + dx, y, originZ + dz)
                                    == AmethystFaceState.STRIPPED) {
                                ++strippedFaces;
                            }
                        }
                    }
                    if (kelpRuns != null) {
                        kelpRuns[column] = kelpBest;
                        if (kelpRun >= 6) {
                            ++kelpPlants;
                        }
                    }
                    if (caveVineRuns != null) {
                        caveVineRuns[column] = caveVineBest;
                    }
                    if (vineRuns != null) {
                        vineRuns[column] = vineBest;
                    }
                    if (bambooRuns != null) {
                        bambooRuns[column] = bambooBest;
                    }
                }
            }

            int growthScore = 0;
            int plantSignals = 0;
            String plantReason = null;
            if (module.vines.get() && vineRuns != null) {
                int minRun = SusChunkTuning.vineMinRun(sens);
                int minCols = SusChunkTuning.vineMinColumns(sens);
                int cols = 0;
                int best = 0;
                for (int run : vineRuns) {
                    if (run >= minRun && run <= 50) {
                        ++cols;
                        growthScore += run;
                        best = Math.max(best, run);
                    }
                }
                if (cols > 0) {
                    ++plantSignals;
                }
                if (cols >= minCols) {
                    plantReason = "Jungle Vines (" + best + " tall)";
                }
            }
            if (module.caveVines.get() && caveVineRuns != null) {
                int minRun = SusChunkTuning.caveVineMinRun(sens);
                int minCols = SusChunkTuning.caveVineMinColumns(sens);
                int cols = 0;
                int best = 0;
                for (int run : caveVineRuns) {
                    if (run >= minRun && run <= 50) {
                        ++cols;
                        growthScore += run;
                        best = Math.max(best, run);
                    }
                }
                if (caveVineBerries > 0) {
                    growthScore += caveVineBerries;
                }
                if (cols > 0 || caveVineBerries >= minCols) {
                    ++plantSignals;
                }
                if (cols >= minCols && plantReason == null) {
                    plantReason = "Cave Vines (" + best + " tall)";
                } else if (cols >= minCols) {
                    growthScore += best;
                }
            }
            if (module.kelp.get() && kelpRuns != null) {
                int minRun = SusChunkTuning.kelpMinRun(sens);
                int minCols = SusChunkTuning.kelpMinColumns(sens);
                int cols = 0;
                int best = 0;
                for (int run : kelpRuns) {
                    if (run >= minRun && run <= 50) {
                        ++cols;
                        growthScore += run;
                        best = Math.max(best, run);
                    }
                }
                if (cols > 0) {
                    ++plantSignals;
                }
                if (cols >= minCols && plantReason == null) {
                    plantReason = "Tall Kelp (" + best + " tall)";
                } else if (cols >= minCols) {
                    growthScore += best;
                }
                if (kelpPlants >= 8 && fullKelpPlants == kelpPlants) {
                    if (plantReason == null) {
                        plantReason = "Grown Kelp (" + kelpPlants + ")";
                    }
                }
                if (maxAgeKelp >= minCols && plantReason == null) {
                    plantReason = "Mature Kelp (" + maxAgeKelp + ")";
                }
            }
            if (module.bamboo.get() && bambooRuns != null) {
                int minRun = SusChunkTuning.bambooMinRun(sens);
                int maxRun = SusChunkTuning.bambooMaxRun(sens);
                int minCols = SusChunkTuning.bambooMinColumns(sens);
                int cols = 0;
                int best = 0;
                for (int run : bambooRuns) {
                    if (run >= minRun && run <= maxRun) {
                        ++cols;
                        growthScore += run;
                        best = Math.max(best, run);
                    }
                }
                if (cols > 0) {
                    ++plantSignals;
                }
                if (cols >= minCols && plantReason == null) {
                    plantReason = "Bamboo (" + best + " tall)";
                } else if (cols >= minCols) {
                    growthScore += best;
                }
            }
            int cocoaMin = SusChunkTuning.cocoaMin(sens);
            if (module.cocoa.get() && cocoaCount >= cocoaMin) {
                growthScore += cocoaCount * 5;
                ++plantSignals;
                if (plantReason == null) {
                    plantReason = "Cocoa Beans (" + cocoaCount + ")";
                }
            }

            ChunkScanCache metrics = new ChunkScanCache(strippedFaces, harvestedClusters, calciteShell,
                    geodeBandCalcite, geodeBandAmethystLike, growthScore, List.of());
            List<GeodeCandidate> geodeCandidates = module.amethyst.get()
                    ? this.collectGeodeCandidates(mc, chunk, chunkPos, metrics)
                    : List.of();
            ChunkScanCache cache = new ChunkScanCache(strippedFaces, harvestedClusters, calciteShell,
                    geodeBandCalcite, geodeBandAmethystLike, growthScore, geodeCandidates);
            this.scanCache.put(chunkPos, cache);

            if (plantReason != null) {
                this.recordHit(chunkPos, plantReason);
            } else if (plantSignals >= 2 && growthScore >= SusChunkTuning.growthScoreRequired(sens) / 2) {
                this.recordHit(chunkPos, "Mixed growth");
            }
            if (module.rotatedDeepslate.get() && rotatedDeepslate >= 3) {
                this.recordHit(chunkPos, "Rotated deepslate (" + rotatedDeepslate + ")");
            }
            if (module.beeNest.get() && beehives >= 1) {
                this.recordHit(chunkPos, "Beehive (" + beehives + ")");
            }
            return cache;
        }

        private List<GeodeCandidate> collectGeodeCandidates(Minecraft mc, LevelChunk chunk, ChunkPos chunkPos,
                                                            ChunkScanCache cache) {
            List<GeodeCandidate> out = new ArrayList<>();
            int sens = module.sensitivity.getInt();
            int stripped = cache.stripped;
            int harvested = cache.harvested;
            int calciteShell = cache.calcite;
            int geodeBlocks = cache.geodeAmethystLike;

            if (stripped >= SusChunkTuning.strippedThreshold(sens)) {
                out.add(this.candidateFromChunkCenter(chunkPos, "Stripped Geode (" + stripped + " faces)"));
            }
            int harvestNeed = SusChunkTuning.harvestClusterNeed(sens);
            if (harvested >= harvestNeed && calciteShell >= 4) {
                out.add(this.candidateFromChunkCenter(chunkPos, "Harvested Geode (" + harvested + " clusters)"));
            }
            if (calciteShell >= 32 && (stripped >= 1 || harvested >= 2)) {
                out.add(this.candidateFromChunkCenter(chunkPos, "Raided Geode Shell"));
            }
            int clusterNeed = SusChunkTuning.clusterThreshold(sens);
            if (geodeBlocks >= clusterNeed / 2) {
                GeodeCandidate cluster = this.findAmethystClusterCandidate(mc, chunk, chunkPos, clusterNeed);
                if (cluster != null) {
                    out.add(cluster);
                }
            }
            GeodeCandidate light = this.lightGeodeCandidate(mc, chunkPos, sens);
            if (light != null) {
                out.add(light);
            }
            return out;
        }

        private GeodeCandidate candidateFromChunkCenter(ChunkPos chunkPos, String reason) {
            return new GeodeCandidate(chunkPos.x, chunkPos.z,
                    chunkPos.getMinBlockX() + 8.0, chunkPos.getMinBlockZ() + 8.0, reason);
        }

        private GeodeCandidate findAmethystClusterCandidate(Minecraft mc, LevelChunk chunk, ChunkPos chunkPos,
                                                          int threshold) {
            int minX = chunkPos.getMinBlockX();
            int minZ = chunkPos.getMinBlockZ();
            int maxX = minX + 15;
            int maxZ = minZ + 15;
            Set<Long> visited = new HashSet<>();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int dx = 0; dx < 16; ++dx) {
                for (int dz = 0; dz < 16; ++dz) {
                    for (int y = GEODE_MIN_Y; y <= GEODE_MAX_Y; ++y) {
                        cursor.set(minX + dx, y, minZ + dz);
                        if (!isAmethystLike(chunk.getBlockState(cursor).getBlock())) {
                            continue;
                        }
                        long key = cursor.asLong();
                        if (!visited.add(key)) {
                            continue;
                        }
                        ClusterFill fill = this.floodFillAmethystCluster(mc, chunk, cursor, minX, maxX, minZ, maxZ, visited);
                        if (fill.size >= threshold) {
                            double cx = fill.sumX / (double) fill.size + 0.5;
                            double cz = fill.sumZ / (double) fill.size + 0.5;
                            int chunkX = ((int) cx) >> 4;
                            int chunkZ = ((int) cz) >> 4;
                            return new GeodeCandidate(chunkX, chunkZ, cx, cz,
                                    "Amethyst Cluster (" + fill.size + " blocks)");
                        }
                    }
                }
            }
            return null;
        }

        private static final class ClusterFill {
            int size;
            long sumX;
            long sumZ;
        }

        private ClusterFill floodFillAmethystCluster(Minecraft mc, LevelChunk chunk, BlockPos start,
                                                     int minX, int maxX, int minZ, int maxZ,
                                                     Set<Long> visited) {
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(start.immutable());
            ClusterFill fill = new ClusterFill();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            while (!queue.isEmpty() && fill.size < MAX_CLUSTER_FLOOD) {
                BlockPos current = queue.poll();
                ++fill.size;
                fill.sumX += current.getX();
                fill.sumZ += current.getZ();
                for (int[] offset : AMETHYST_NEIGHBORS) {
                    cursor.set(current.getX() + offset[0], current.getY() + offset[1], current.getZ() + offset[2]);
                    if (cursor.getY() < GEODE_MIN_Y || cursor.getY() > GEODE_MAX_Y) {
                        continue;
                    }
                    long key = cursor.asLong();
                    if (visited.contains(key)) {
                        continue;
                    }
                    if (!this.isAmethystLikeAt(mc, chunk, cursor, minX, maxX, minZ, maxZ)) {
                        continue;
                    }
                    visited.add(key);
                    queue.add(cursor.immutable());
                }
            }
            return fill;
        }

        private boolean isAmethystLikeAt(Minecraft mc, LevelChunk chunk, BlockPos pos,
                                         int minX, int maxX, int minZ, int maxZ) {
            BlockState state;
            if (pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ) {
                state = chunk.getBlockState(pos);
            } else {
                if (mc.level == null || !mc.level.hasChunkAt(pos)) {
                    return false;
                }
                state = mc.level.getBlockState(pos);
            }
            return isAmethystLike(state.getBlock());
        }

        private GeodeCandidate lightGeodeCandidate(Minecraft mc, ChunkPos chunkPos, int sens) {
            int[] growth = ServerLightCache.get().growthHistogram(chunkPos.x, chunkPos.z);
            if (isGrownGeode(growth, sens)) {
                return this.candidateFromChunkCenter(chunkPos, "Grown Geode (light ratio)");
            }
            List<BlockPos> cells = ServerLightCache.get().light5Positions(chunkPos.x, chunkPos.z);
            if (cells.size() < LIGHT5_MIN_HITS) {
                return null;
            }
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int hidden = 0;
            double sumX = 0.0;
            double sumZ = 0.0;
            for (BlockPos cell : cells) {
                if (cell.getY() > LIGHT5_SURFACE_Y) {
                    continue;
                }
                BlockState state = mc.level.getBlockState(cell);
                if ((state.isAir() || state.is(Blocks.AMETHYST_CLUSTER))
                        && hasAmethystNeighbour(mc, cell, cursor)) {
                    ++hidden;
                    sumX += cell.getX();
                    sumZ += cell.getZ();
                }
            }
            if (hidden < LIGHT5_MIN_HITS) {
                return null;
            }
            int need = SusChunkTuning.hiddenGeodeCellsRequired(HIDDEN_GEODE_CELLS, sens);
            if (hidden < need) {
                return null;
            }
            return new GeodeCandidate(chunkPos.x, chunkPos.z, sumX / hidden + 0.5, sumZ / hidden + 0.5,
                    "Hidden Geode (" + hidden + " cells)");
        }

        private void applyGeodeVotes(Minecraft mc) {
            if (!module.amethyst.get() || mc.player == null) {
                return;
            }
            ChunkPos center = mc.player.chunkPosition();
            int radius = simDistance();
            List<GeodeCandidate> all = new ArrayList<>();
            for (Map.Entry<ChunkPos, ChunkScanCache> entry : this.scanCache.entrySet()) {
                ChunkPos pos = entry.getKey();
                if (Math.abs(pos.x - center.x) > radius || Math.abs(pos.z - center.z) > radius) {
                    continue;
                }
                all.addAll(entry.getValue().geodeCandidates);
            }
            if (all.isEmpty()) {
                return;
            }

            int voteThreshold = SusChunkTuning.geodeVoteThreshold(module.sensitivity.getInt());
            int simDist = radius;
            Map<ChunkPos, String> geodeFlags = new HashMap<>();
            for (List<GeodeCandidate> group : this.groupGeodesByProximity(all, simDist)) {
                if (group.size() == 1) {
                    GeodeCandidate g = group.get(0);
                    geodeFlags.putIfAbsent(new ChunkPos(g.chunkX(), g.chunkZ()), g.reason());
                } else {
                    Map<Long, Integer> votes = new HashMap<>();
                    Map<Long, String> reasons = new HashMap<>();
                    for (GeodeCandidate g : group) {
                        long key = ChunkPos.asLong(g.chunkX(), g.chunkZ());
                        votes.merge(key, 1, Integer::sum);
                        reasons.putIfAbsent(key, g.reason());
                    }
                    votes.entrySet().stream()
                            .filter(e -> e.getValue() >= voteThreshold)
                            .sorted(Comparator.comparingInt((Map.Entry<Long, Integer> e) -> e.getValue()).reversed())
                            .limit(MAX_GEODE_FLAGS_PER_GROUP)
                            .forEach(e -> geodeFlags.putIfAbsent(
                                    new ChunkPos(ChunkPos.getX(e.getKey()), ChunkPos.getZ(e.getKey())),
                                    reasons.get(e.getKey())));
                }
            }

            for (Map.Entry<ChunkPos, String> entry : geodeFlags.entrySet()) {
                this.recordHit(entry.getKey(), entry.getValue());
            }
        }

        private List<List<GeodeCandidate>> groupGeodesByProximity(List<GeodeCandidate> geodes, int simDist) {
            double linkDist = simDist * 2.5;
            List<List<GeodeCandidate>> groups = new ArrayList<>();
            boolean[] visited = new boolean[geodes.size()];
            for (int i = 0; i < geodes.size(); ++i) {
                if (visited[i]) {
                    continue;
                }
                ArrayDeque<Integer> queue = new ArrayDeque<>();
                queue.add(i);
                visited[i] = true;
                List<GeodeCandidate> group = new ArrayList<>();
                while (!queue.isEmpty()) {
                    int idx = queue.poll();
                    GeodeCandidate curr = geodes.get(idx);
                    group.add(curr);
                    for (int j = 0; j < geodes.size(); ++j) {
                        if (visited[j]) {
                            continue;
                        }
                        GeodeCandidate other = geodes.get(j);
                        double dist = Math.hypot(curr.chunkX() - other.chunkX(), curr.chunkZ() - other.chunkZ());
                        if (dist <= linkDist) {
                            visited[j] = true;
                            queue.add(j);
                        }
                    }
                }
                groups.add(group);
            }
            return groups;
        }

        private enum AmethystFaceState {
            STRIPPED,
            HAS_GROWTH,
            UNKNOWN
        }

        private AmethystFaceState classifyBuddingAmethyst(Minecraft mc, LevelChunk chunk,
                                                          BlockPos.MutableBlockPos cursor, int x, int y, int z) {
            int minX = chunk.getPos().getMinBlockX();
            int minZ = chunk.getPos().getMinBlockZ();
            int maxX = minX + 15;
            int maxZ = minZ + 15;
            int[][] faceOffsets = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
            boolean sawUnknown = false;
            for (int[] offset : faceOffsets) {
                int nx = x + offset[0];
                int ny = y + offset[1];
                int nz = z + offset[2];
                cursor.set(nx, ny, nz);
                BlockState neighbor;
                if (nx >= minX && nx <= maxX && nz >= minZ && nz <= maxZ) {
                    neighbor = chunk.getBlockState(cursor);
                } else {
                    if (mc.level == null || !mc.level.hasChunkAt(cursor)) {
                        sawUnknown = true;
                        continue;
                    }
                    neighbor = mc.level.getBlockState(cursor);
                }
                if (isAmethystGrowth(neighbor.getBlock())) {
                    return AmethystFaceState.HAS_GROWTH;
                }
            }
            return sawUnknown ? AmethystFaceState.UNKNOWN : AmethystFaceState.STRIPPED;
        }

        private void recordHit(ChunkPos chunkPos, String reason) {
            String family = SusChunkTuning.signalFamily(reason);
            this.hits.putIfAbsent(chunkPos, new ChunkHit(chunkPos, reason, family));
        }

        private void processLightRescans(Minecraft mc) {
            if (this.lightRescans.isEmpty()) {
                return;
            }
            Iterator<Long> iterator = this.lightRescans.iterator();
            if (iterator.hasNext()) {
                long key = iterator.next();
                iterator.remove();
                this.invalidateChunk(new ChunkPos(key));
            }
        }

        private static boolean isGrownGeode(int[] growth, int sensitivity) {
            if (growth == null || growth.length == 0) {
                return false;
            }
            int clusters = growth[0];
            int occupied = 0;
            for (int count : growth) {
                occupied += count;
            }
            if (occupied < MIN_GROWN_SAMPLE || clusters < SusChunkTuning.grownClustersRequired(sensitivity)) {
                return false;
            }
            return (double) clusters / occupied >= GROWN_CLUSTER_RATIO;
        }

        private static boolean hasAmethystNeighbour(Minecraft mc, BlockPos cell, BlockPos.MutableBlockPos cursor) {
            for (int dx = -1; dx <= 1; ++dx) {
                for (int dy = -1; dy <= 1; ++dy) {
                    for (int dz = -1; dz <= 1; ++dz) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        cursor.set(cell.getX() + dx, cell.getY() + dy, cell.getZ() + dz);
                        Block block = mc.level.getBlockState(cursor).getBlock();
                        if (block == Blocks.BUDDING_AMETHYST || block == Blocks.AMETHYST_BLOCK
                                || isAmethystGrowth(block)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        public boolean hasAmethystGrowthOnAnyFace(BlockPos.MutableBlockPos cursor, int x, int y, int z) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return false;
            }
            LevelChunk chunk = mc.level.getChunkSource().getChunk(x >> 4, z >> 4, false);
            if (chunk == null) {
                return false;
            }
            return classifyBuddingAmethyst(mc, chunk, cursor, x, y, z) == AmethystFaceState.HAS_GROWTH;
        }

        public static boolean isAmethystGrowth(Block block) {
            return block == Blocks.AMETHYST_CLUSTER || block == Blocks.LARGE_AMETHYST_BUD
                    || block == Blocks.MEDIUM_AMETHYST_BUD || block == Blocks.SMALL_AMETHYST_BUD;
        }

        public static boolean isAmethystLike(Block block) {
            return isAmethystGrowth(block) || block == Blocks.AMETHYST_BLOCK || block == Blocks.BUDDING_AMETHYST;
        }

        public static int[] overlayDims(int sensitivity) {
            return new int[] {1, 1};
        }

        public int viewDist(Minecraft mc) {
            return mc.options == null ? 8 : mc.options.getEffectiveRenderDistance();
        }

        private int simDistance() {
            return Math.clamp(module.simulationDistance.getInt(), 2, 32);
        }

        public record ChunkHit(ChunkPos pos, String reason, String family) {}
    }
}

