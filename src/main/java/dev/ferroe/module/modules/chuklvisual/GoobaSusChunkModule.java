package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.*;
import dev.ferroe.util.Colors;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/**
 * Gooba Sus Chunk Finder - faithful port of Gooba-Build-V3's SusChunkFinder
 * (ru.avdeeeeeva.module.impl.donut.SusChunkFinder), adapted to Ferroe's Mojang-mapped API
 * and single-threaded per-tick scan budget instead of V3's own worker-thread pool.
 *
 * Scoring: an amethyst-geode "standard" scan (candle markers + amethyst clusters, grown via
 * flood-fill clustering) and a "light-only" scan (candidate light-level-4/5 air pockets, grown
 * via sphere fitting) exactly as in V3; plus V3's growth-signal check (stone touching amethyst,
 * full beehives, long hanging vines) used to flag nearby cells even before a geode is "grown".
 */
public class GoobaSusChunkModule extends ChuklVisualModule {
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 64;
    private static final int[][] NEIGHBORS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int MAX_HITS_PER_CHUNK = 9000;
    private static final int MIN_THRESHOLD = 6;

    public final SliderSetting sensitivity = addSetting(new SliderSetting("Sensitivity", "Lower finds more", 5, 1, 20, 1));
    public final SliderSetting growthRange = addSetting(new SliderSetting("Growth Range", "How far around a geode counts as the same area", 5, 2, 16, 1));
    public final SliderSetting radius = addSetting(new SliderSetting("Scan Radius", "Chunks around you to scan", 8, 2, 12, 1));
    public final BooleanSetting chat = addSetting(new BooleanSetting("Chat Alerts", "Tell me in chat when something is found", true));
    public final BooleanSetting espChunk = addSetting(new BooleanSetting("Chunk Boxes", "Highlight whole flagged chunks/areas", true));
    public final ColorSetting chunkColor = addSetting(new ColorSetting("Chunk Color", "Flagged chunk color", 0xFFFF0000));
    public final SliderSetting alpha = addSetting(new SliderSetting("Alpha", "Chunk box opacity", 200, 0, 255, 1));
    public final SliderSetting boxY = addSetting(new SliderSetting("Box Level", "Y level of chunk boxes", 63, -64, 320, 1));
    public final SliderSetting boxH = addSetting(new SliderSetting("Box Size", "Height of chunk boxes", 8, 1, 64, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Draw a line to each flagged chunk", false));

    // raw per-chunk scan results, classified state and caches - mirrors V3's fields 1:1
    private final java.util.Map<ChunkPos, GscFLeakScan.GrowthSignal> growthScores = new ConcurrentHashMap<>();
    private volatile Set<ChunkPos> growthCells = java.util.Collections.emptySet();
    private final java.util.Map<ChunkPos, Raw> raw = new ConcurrentHashMap<>();
    private final Set<ChunkPos> ungrownChunks = ConcurrentHashMap.newKeySet();
    private final Set<ChunkPos> confirmedGrownChunks = ConcurrentHashMap.newKeySet();
    private final java.util.Map<ChunkPos, Integer> geodeChunkHits = new ConcurrentHashMap<>();
    private final Set<ChunkPos> notifiedChunks = ConcurrentHashMap.newKeySet();
    private volatile List<SusRegion> cachedRegions = java.util.Collections.emptyList();
    private final java.util.Map<Long, Long> lastScan = newScanMap();
    private int ticks;
    private int appliedThreshold = -1;

    public GoobaSusChunkModule() {
        super("Gooba Sus Chunk Finder", "Finds sus player-loaded chunks (amethyst geode cavities and growth signs)");
    }

    @Override
    protected void onEnable() {
        growthScores.clear();
        growthCells = java.util.Collections.emptySet();
        raw.clear();
        ungrownChunks.clear();
        confirmedGrownChunks.clear();
        geodeChunkHits.clear();
        notifiedChunks.clear();
        cachedRegions = java.util.Collections.emptyList();
        lastScan.clear();
        ticks = 0;
        appliedThreshold = -1;
    }

    @Override
    protected void onDisable() {
        growthScores.clear();
        growthCells = java.util.Collections.emptySet();
        raw.clear();
        ungrownChunks.clear();
        confirmedGrownChunks.clear();
        geodeChunkHits.clear();
        notifiedChunks.clear();
        cachedRegions = java.util.Collections.emptyList();
    }

    private int threshold() {
        return Math.max(MIN_THRESHOLD, sensitivity.getInt() * 3);
    }

    private int effectiveSusRadius() {
        return Math.round(growthRange.getFloat());
    }

    @Override
    public void onTick() {
        Minecraft mc = mc();
        if (mc.level == null || mc.player == null) return;
        ticks++;

        int threshold = threshold();
        if (threshold != appliedThreshold) {
            boolean first = appliedThreshold < 0;
            appliedThreshold = threshold;
            if (!first) reclassifyAll(threshold);
        }

        // scan nearby chunks on a time budget, nearest-first (ChuklVisualModule.scan), instead of
        // V3's own ScanOrder + background worker threads - same effect, simpler and Android-safe.
        scan(lastScan, radius.getInt(), 1500, (cp, chunk) -> {
            try {
                scanChunk(mc.level, chunk);
            } catch (Throwable ignored) {
            }
        });

        if (ticks % 10 == 0) pruneFarClusters();
        if (ticks % 5 == 0) {
            try {
                cachedRegions = calculateSusRegions();
            } catch (Throwable ignored) {
            }
            growthCells = calculateGrowthCells();
        }
    }

    private void pruneFarClusters() {
        Minecraft mc = mc();
        if (mc.player == null) return;
        int maxDist = radius.getInt() + 6;
        ChunkPos playerPos = mc.player.chunkPosition();
        Set<ChunkPos> allKnown = new HashSet<>();
        allKnown.addAll(ungrownChunks);
        allKnown.addAll(confirmedGrownChunks);
        allKnown.addAll(geodeChunkHits.keySet());
        allKnown.addAll(raw.keySet());
        allKnown.addAll(growthScores.keySet());
        for (ChunkPos cp : allKnown) {
            int dx = Math.abs(cp.x - playerPos.x);
            int dz = Math.abs(cp.z - playerPos.z);
            if (Math.max(dx, dz) > maxDist) unloadChunk(cp);
        }
    }

    private void unloadChunk(ChunkPos cp) {
        raw.remove(cp);
        growthScores.remove(cp);
        geodeChunkHits.remove(cp);
        ungrownChunks.remove(cp);
        confirmedGrownChunks.remove(cp);
        notifiedChunks.remove(cp);
    }

    private void classify(ChunkPos pos, Raw result, int threshold) {
        Part standard = result.standard();
        if (standard != null) {
            boolean grown = standard.cluster() != null && standard.hits() >= threshold;
            geodeChunkHits.put(pos, grown ? standard.hits() : 0);
            if (grown) {
                confirmedGrownChunks.add(pos);
                ungrownChunks.remove(pos);
                notify(pos, standard.hits());
                return;
            }
            if (!confirmedGrownChunks.contains(pos)) {
                ungrownChunks.add(pos);
                notify(pos, standard.hits());
            }
        }
        if (!confirmedGrownChunks.contains(pos)) {
            Part light = result.light();
            if (light.cluster() != null && light.hits() >= threshold) {
                geodeChunkHits.put(pos, light.hits());
                confirmedGrownChunks.add(pos);
                ungrownChunks.remove(pos);
                notify(pos, light.hits());
            } else if (!ungrownChunks.contains(pos)) {
                dropResults(pos);
            }
        }
    }

    private void notify(ChunkPos pos, int hits) {
        if (chat.get() && notifiedChunks.add(pos)) {
            chat("Sus chunk at " + (pos.getMinBlockX() + 8) + " " + (pos.getMinBlockZ() + 8) + " (hits " + hits + ")");
        }
    }

    private void reclassifyAll(int threshold) {
        geodeChunkHits.clear();
        ungrownChunks.clear();
        confirmedGrownChunks.clear();
        for (var entry : raw.entrySet()) classify(entry.getKey(), entry.getValue(), threshold);
        try {
            cachedRegions = calculateSusRegions();
        } catch (Throwable ignored) {
        }
    }

    private void dropResults(ChunkPos cp) {
        geodeChunkHits.remove(cp);
        ungrownChunks.remove(cp);
        confirmedGrownChunks.remove(cp);
    }

    private void scanChunk(Level world, LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        GscFLeakScan.GrowthSignal signal = GscFLeakScan.growthSignal(world, chunk);
        if (signal == GscFLeakScan.GrowthSignal.NONE) growthScores.remove(pos);
        else growthScores.put(pos, signal);

        if (confirmedGrownChunks.contains(pos)) return;
        BlockPos center = findGeodeCenter(chunk);
        Part standard = center != null ? scanChunkStandardWithCenter(world, chunk, center) : null;
        Part light = scanChunkLightOnly(world, chunk);
        if (light == Part.RUINED) {
            raw.remove(pos);
            unloadChunk(pos);
            return;
        }
        Raw result = new Raw(standard, light);
        raw.put(pos, result);
        classify(pos, result, threshold());
    }

    private Set<ChunkPos> calculateGrowthCells() {
        if (growthScores.isEmpty()) return java.util.Collections.emptySet();
        int thr = Math.max(1, Math.min(20, Math.round(sensitivity.getFloat() * 12.0F / 5.0F)));
        List<ChunkPos> flagged = new ArrayList<>();
        for (var entry : growthScores.entrySet()) if (entry.getValue().passes(thr, true)) flagged.add(entry.getKey());
        if (flagged.isEmpty()) return java.util.Collections.emptySet();
        flagged.sort((a, b) -> a.x != b.x ? Integer.compare(a.x, b.x) : Integer.compare(a.z, b.z));
        return GscFRegionJoiner.build(flagged, effectiveSusRadius());
    }

    // ---- standard (amethyst geode) scan: candle + cluster hit flood-fill around a geode center ----
    private Part scanChunkStandardWithCenter(Level world, LevelChunk chunk, BlockPos center) {
        GscFLight lights = new GscFLight(world);
        ChunkPos chunkPos = chunk.getPos();
        Set<BlockPos> clusterHits = new HashSet<>();
        int visibleBudding = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nbPos = new BlockPos.MutableBlockPos();
        int startX = chunkPos.getMinBlockX();
        int startZ = chunkPos.getMinBlockZ();
        int minX = Math.max(startX - 2, center.getX() - 8);
        int maxX = Math.min(startX + 17, center.getX() + 8);
        int minY = Math.max(MIN_Y, center.getY() - 8);
        int maxY = Math.min(MAX_Y, center.getY() + 8);
        int minZ = Math.max(startZ - 2, center.getZ() - 8);
        int maxZ = Math.min(startZ + 17, center.getZ() + 8);

        outer:
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    pos.set(x, y, z);
                    BlockState state = world.getBlockState(pos);
                    if (state.is(Blocks.RED_CANDLE_CAKE)) {
                        boolean hasOpenNeighbor = false;
                        for (int[] d : NEIGHBORS) {
                            nbPos.set(x + d[0], y + d[1], z + d[2]);
                            BlockState ns = world.getBlockState(nbPos);
                            if ((ns.isAir() || ns.is(Blocks.WATER) || ns.is(Blocks.SOUL_SAND) || !ns.getFluidState().isEmpty())
                                    && !ns.is(Blocks.AMETHYST_CLUSTER)) {
                                hasOpenNeighbor = true;
                                break;
                            }
                        }
                        if (hasOpenNeighbor) visibleBudding++;
                    } else if (state.is(Blocks.AMETHYST_CLUSTER)) {
                        clusterHits.add(pos.immutable());
                        if (clusterHits.size() >= MAX_HITS_PER_CHUNK) break outer;
                    } else {
                        if (clusterHits.size() >= MAX_HITS_PER_CHUNK) break outer;
                        boolean isOpen = state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.SOUL_SAND);
                        if (!isOpen) {
                            continue;
                        }
                        int light = lights.get(pos);
                        if (light == 0) {
                            int maxNbLight = 0;
                            boolean hasAirNbAtLight4 = false;
                            for (int[] d : NEIGHBORS) {
                                nbPos.set(x + d[0], y + d[1], z + d[2]);
                                int nbLight = lights.get(nbPos);
                                if (nbLight > maxNbLight) {
                                    maxNbLight = nbLight;
                                    if (nbLight == 4) {
                                        BlockState ns = world.getBlockState(nbPos);
                                        if (ns.isAir() && !ns.is(Blocks.AMETHYST_CLUSTER)) hasAirNbAtLight4 = true;
                                    }
                                }
                            }
                            if (maxNbLight == 4 && hasAirNbAtLight4) clusterHits.add(pos.immutable());
                        }
                    }
                }
            }
        }

        int thresholdVal = 6;
        List<BlockPos> hitList = new ArrayList<>(clusterHits);
        List<Set<BlockPos>> hitClusters = new ArrayList<>();
        boolean[] visited = new boolean[hitList.size()];
        for (int i = 0; i < hitList.size(); i++) {
            if (visited[i]) continue;
            Set<BlockPos> cluster = new HashSet<>();
            Queue<Integer> queue = new ArrayDeque<>();
            queue.add(i);
            visited[i] = true;
            while (!queue.isEmpty()) {
                int cur = queue.poll();
                BlockPos currPos = hitList.get(cur);
                cluster.add(currPos);
                for (int j = 0; j < hitList.size(); j++) {
                    if (!visited[j] && currPos.distSqr(hitList.get(j)) <= 36.0) {
                        visited[j] = true;
                        queue.add(j);
                    }
                }
            }
            if (cluster.size() >= thresholdVal) hitClusters.add(cluster);
        }

        Set<BlockPos> largest = null;
        int maxHits = 0;
        for (Set<BlockPos> c : hitClusters) {
            if (c.size() > maxHits) {
                maxHits = c.size();
                largest = c;
            }
        }
        return new Part(largest != null ? maxHits : 0, largest, visibleBudding);
    }

    // ---- light-only scan: isolated light-4/5 air pockets that sphere-fit into a cavity shape ----
    private Part scanChunkLightOnly(Level world, LevelChunk chunk) {
        GscFLight lights = new GscFLight(world);
        ChunkPos chunkPos = chunk.getPos();
        int startX = chunkPos.getMinBlockX();
        int startZ = chunkPos.getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nbPos = new BlockPos.MutableBlockPos();
        List<BlockPos> candidates = new ArrayList<>();
        Set<Long> light6Sections = new HashSet<>();
        LevelChunkSection[] sections = chunk.getSections();
        int bottomY = chunk.getMinY();

        for (int si = 0; si < sections.length; si++) {
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir()) continue;
            int sectionY = bottomY + (si << 4);
            if (sectionY > MAX_Y || sectionY + 15 < MIN_Y) continue;
            if (section.maybeHas(s -> s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CRYING_OBSIDIAN))) return Part.RUINED;
            if (!section.maybeHas(s -> s.isAir() || !s.getFluidState().isEmpty() || s.is(Blocks.AMETHYST_CLUSTER))) continue;

            for (int ly = 0; ly < 16; ly++) {
                int y = sectionY + ly;
                if (y < MIN_Y || y > MAX_Y) continue;
                for (int dx = 0; dx < 16; dx++) {
                    int x = startX + dx;
                    for (int dz = 0; dz < 16; dz++) {
                        int z = startZ + dz;
                        BlockState state = section.getBlockState(dx, ly, dz);
                        if (!(state.isAir() || !state.getFluidState().isEmpty() || state.is(Blocks.AMETHYST_CLUSTER))) continue;
                        pos.set(x, y, z);
                        int light = lights.get(pos);
                        if (light >= 6) {
                            light6Sections.add(sectionKey(x >> 3, z >> 3));
                            continue;
                        }
                        if (light < 3 || light > 5) continue;
                        boolean ruined = false;
                        for (int[] d : NEIGHBORS) {
                            nbPos.set(x + d[0], y + d[1], z + d[2]);
                            BlockState ns = world.getBlockState(nbPos);
                            if (ns.is(Blocks.MAGMA_BLOCK) || ns.is(Blocks.CRYING_OBSIDIAN)) {
                                ruined = true;
                                break;
                            }
                        }
                        if (ruined) return Part.RUINED;
                        boolean isLocalMax = true;
                        for (int[] d : NEIGHBORS) {
                            nbPos.set(x + d[0], y + d[1], z + d[2]);
                            int nbLight = lights.get(nbPos);
                            if (nbLight >= 6) {
                                light6Sections.add(sectionKey(x >> 3, z >> 3));
                                isLocalMax = false;
                                break;
                            }
                            if (nbLight > light) {
                                isLocalMax = false;
                                break;
                            }
                        }
                        if (isLocalMax) candidates.add(new BlockPos(x, y, z));
                    }
                }
            }
        }

        List<BlockPos> filtered = new ArrayList<>();
        for (BlockPos p : candidates) {
            if (!light6Sections.contains(sectionKey(p.getX() >> 3, p.getZ() >> 3))) filtered.add(p);
        }

        int thresholdVal = 6;
        if (filtered.size() < thresholdVal) return Part.NONE;

        List<List<BlockPos>> clusters = new ArrayList<>();
        boolean[] visited = new boolean[filtered.size()];
        for (int i = 0; i < filtered.size(); i++) {
            if (visited[i]) continue;
            Queue<Integer> queue = new ArrayDeque<>();
            groupCluster(visited, i, queue, filtered, thresholdVal, clusters);
        }

        int bestHits = 0;
        Set<BlockPos> bestCluster = new HashSet<>();
        for (List<BlockPos> cluster : clusters) {
            int n = cluster.size();
            if (n < thresholdVal) continue;
            double sumX = 0, sumY = 0, sumZ = 0;
            for (BlockPos p : cluster) {
                sumX += p.getX();
                sumY += p.getY();
                sumZ += p.getZ();
            }
            double meanX = sumX / n, meanY = sumY / n, meanZ = sumZ / n;
            double[][] a = new double[4][4];
            double[] b = new double[4];
            for (BlockPos p : cluster) {
                double dx = p.getX() - meanX, dy = p.getY() - meanY, dz = p.getZ() - meanZ;
                double rSq = dx * dx + dy * dy + dz * dz;
                double[] row = {dx, dy, dz, 1.0};
                for (int r = 0; r < 4; r++) {
                    for (int c = 0; c < 4; c++) a[r][c] += row[r] * row[c];
                    b[r] += row[r] * rSq;
                }
            }
            double[] sol = solve4x4(a, b);
            if (sol == null) continue;
            double ox = sol[0] / 2.0, oy = sol[1] / 2.0, oz = sol[2] / 2.0;
            double rSq = sol[3] + ox * ox + oy * oy + oz * oz;
            if (rSq <= 0.0) continue;
            double sphereRadius = Math.sqrt(rSq);
            double centerX = meanX + ox, centerY = meanY + oy, centerZ = meanZ + oz;
            if (sphereRadius < 3.0 || sphereRadius > 7.0) continue;

            double sumRadDiff = 0, dirSumX = 0, dirSumY = 0, dirSumZ = 0;
            Set<Integer> octants = new HashSet<>();
            int minXVal = Integer.MAX_VALUE, maxXVal = Integer.MIN_VALUE;
            int minYVal = Integer.MAX_VALUE, maxYVal = Integer.MIN_VALUE;
            int minZVal = Integer.MAX_VALUE, maxZVal = Integer.MIN_VALUE;
            for (BlockPos p : cluster) {
                double dx = p.getX() - centerX, dy = p.getY() - centerY, dz = p.getZ() - centerZ;
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist < 1.0E-4) dist = 1.0;
                sumRadDiff += Math.abs(dist - sphereRadius);
                dirSumX += dx / dist;
                dirSumY += dy / dist;
                dirSumZ += dz / dist;
                octants.add((dx >= 0 ? 1 : 0) | (dy >= 0 ? 1 : 0) << 1 | (dz >= 0 ? 1 : 0) << 2);
                minXVal = Math.min(minXVal, p.getX());
                maxXVal = Math.max(maxXVal, p.getX());
                minYVal = Math.min(minYVal, p.getY());
                maxYVal = Math.max(maxYVal, p.getY());
                minZVal = Math.min(minZVal, p.getZ());
                maxZVal = Math.max(maxZVal, p.getZ());
            }
            double meanRadError = sumRadDiff / n;
            if (meanRadError > 1.35 || octants.size() < 3) continue;
            double asymmetry = Math.sqrt(dirSumX * dirSumX + dirSumY * dirSumY + dirSumZ * dirSumZ) / n;
            if (asymmetry > 0.72) continue;
            pos.set((int) Math.round(centerX), (int) Math.round(centerY), (int) Math.round(centerZ));
            if (lights.get(pos) > 3) continue;
            int sizeX = maxXVal - minXVal + 1, sizeY = maxYVal - minYVal + 1, sizeZ = maxZVal - minZVal + 1;
            if ((sizeX >= 3 || sizeZ >= 3) && sizeX + sizeZ >= 6 && sizeY >= 2 && n > bestHits) {
                bestHits = n;
                bestCluster = new HashSet<>(cluster);
            }
        }
        return bestHits >= thresholdVal ? new Part(bestHits, bestCluster, 0) : Part.NONE;
    }

    private void groupCluster(boolean[] visited, int i, Queue<Integer> queue, List<BlockPos> candidates, int thresholdVal, List<List<BlockPos>> clusters) {
        List<BlockPos> cluster = new ArrayList<>();
        queue.add(i);
        visited[i] = true;
        while (!queue.isEmpty()) {
            int cur = queue.poll();
            BlockPos currPos = candidates.get(cur);
            cluster.add(currPos);
            for (int j = 0; j < candidates.size(); j++) {
                if (!visited[j] && currPos.distSqr(candidates.get(j)) <= 121.0) {
                    visited[j] = true;
                    queue.add(j);
                }
            }
        }
        if (cluster.size() >= thresholdVal) clusters.add(cluster);
    }

    private static double[] solve4x4(double[][] a, double[] b) {
        int n = 4;
        double[][] m = new double[4][5];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(a[i], 0, m[i], 0, 4);
            m[i][4] = b[i];
        }
        for (int i = 0; i < n; i++) {
            int maxRow = i;
            for (int k = i + 1; k < n; k++) if (Math.abs(m[k][i]) > Math.abs(m[maxRow][i])) maxRow = k;
            double[] tmp = m[i];
            m[i] = m[maxRow];
            m[maxRow] = tmp;
            if (Math.abs(m[i][i]) < 1.0E-9) return null;
            for (int k = i + 1; k < n; k++) {
                double factor = m[k][i] / m[i][i];
                for (int j = i; j <= n; j++) m[k][j] -= factor * m[i][j];
            }
        }
        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = 0;
            for (int j = i + 1; j < n; j++) sum += m[i][j] * x[j];
            x[i] = (m[i][n] - sum) / m[i][i];
        }
        return x;
    }

    private static boolean isGeodeBlock(BlockState s) {
        return s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST)
                || s.is(Blocks.BLACK_CANDLE_CAKE) || s.is(Blocks.RED_CANDLE_CAKE);
    }

    private BlockPos findGeodeCenter(LevelChunk chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int startX = chunkPos.getMinBlockX();
        int startZ = chunkPos.getMinBlockZ();
        long sumX = 0, sumY = 0, sumZ = 0;
        int count = 0;
        LevelChunkSection[] sections = chunk.getSections();
        int bottomY = chunk.getMinY();
        for (int si = 0; si < sections.length; si++) {
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir()) continue;
            int sectionY = bottomY + (si << 4);
            if (sectionY > MAX_Y || sectionY + 15 < MIN_Y || !section.maybeHas(GoobaSusChunkModule::isGeodeBlock)) continue;
            for (int ly = 0; ly < 16; ly++) {
                int y = sectionY + ly;
                if (y < MIN_Y || y > MAX_Y) continue;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        if (isGeodeBlock(section.getBlockState(lx, ly, lz))) {
                            sumX += startX + lx;
                            sumY += y;
                            sumZ += startZ + lz;
                            count++;
                        }
                    }
                }
            }
        }
        return count < 5 ? null : new BlockPos((int) (sumX / count), (int) (sumY / count), (int) (sumZ / count));
    }

    private static long sectionKey(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    // ---- sus region calculation: groups flagged chunks, builds simulation-distance boxes ----
    private List<SusRegion> calculateSusRegions() {
        if (geodeChunkHits.isEmpty() && ungrownChunks.isEmpty() && confirmedGrownChunks.isEmpty())
            return java.util.Collections.emptyList();

        int simDist = effectiveSusRadius();
        int thresh = Math.max(1, sensitivity.getInt() * 3);
        Set<ChunkPos> allChunkPos = new HashSet<>(geodeChunkHits.keySet());
        allChunkPos.addAll(ungrownChunks);
        allChunkPos.addAll(confirmedGrownChunks);
        List<ChunkPos> chunkList = new ArrayList<>(allChunkPos);
        List<GeodeStructure> structures = new ArrayList<>();
        Set<ChunkPos> visited = new HashSet<>();

        for (ChunkPos start : chunkList) {
            if (visited.contains(start)) continue;
            List<ChunkPos> group = new ArrayList<>();
            Queue<ChunkPos> queue = new ArrayDeque<>();
            queue.add(start);
            visited.add(start);
            int minCx = start.x, maxCx = start.x, minCz = start.z, maxCz = start.z;
            int maxHits = 0;
            int totalHits = 0;

            while (!queue.isEmpty()) {
                ChunkPos curr = queue.poll();
                group.add(curr);
                minCx = Math.min(minCx, curr.x);
                maxCx = Math.max(maxCx, curr.x);
                minCz = Math.min(minCz, curr.z);
                maxCz = Math.max(maxCz, curr.z);
                int hits = geodeChunkHits.getOrDefault(curr, 0);
                totalHits += hits;
                maxHits = Math.max(maxHits, hits);
                for (ChunkPos other : chunkList) {
                    if (!visited.contains(other)
                            && Math.abs(curr.x - other.x) <= 1 && Math.abs(curr.z - other.z) <= 1
                            && Math.max(maxCx, other.x) - Math.min(minCx, other.x) <= 1
                            && Math.max(maxCz, other.z) - Math.min(minCz, other.z) <= 1) {
                        visited.add(other);
                        queue.add(other);
                    }
                }
            }

            boolean isGrown = maxHits >= thresh || totalHits >= thresh;
            for (ChunkPos cp : group) {
                if (confirmedGrownChunks.contains(cp)) {
                    isGrown = true;
                    break;
                }
            }
            structures.add(new GeodeStructure(minCx, maxCx, minCz, maxCz, group, isGrown));
        }

        List<GeodeStructure> grownList = new ArrayList<>();
        Set<ChunkPos> newMarked = new HashSet<>();
        Set<ChunkPos> newUngrown = new HashSet<>();
        List<GeodeStructure> ungrownList = new ArrayList<>();
        for (GeodeStructure s : structures) {
            if (s.isGrown) {
                grownList.add(s);
                newMarked.addAll(s.chunks);
                confirmedGrownChunks.addAll(s.chunks);
            } else {
                ungrownList.add(s);
                newUngrown.addAll(s.chunks);
            }
        }
        ungrownChunks.clear();
        ungrownChunks.addAll(newUngrown);

        int grownCount = grownList.size();
        if (grownCount == 0) return java.util.Collections.emptyList();

        List<int[]> boxes = new ArrayList<>();
        if (grownCount == 1) {
            GeodeStructure s = grownList.get(0);
            boxes.add(new int[]{s.centerCx() - simDist, s.centerCz() - simDist, s.centerCx() + simDist, s.centerCz() + simDist});
        } else {
            for (GeodeStructure s : grownList) {
                boxes.add(new int[]{s.centerCx() - simDist, s.centerCz() - simDist, s.centerCx() + simDist, s.centerCz() + simDist});
            }
        }

        List<SusRegion> regions = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (int[] box : boxes) {
            String key = box[0] + ":" + box[1] + ":" + box[2] + ":" + box[3];
            if (keys.add(key)) regions.add(new SusRegion(box[0], box[1], box[2], box[3]));
        }
        return regions;
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        if (!espChunk.get()) return;
        int c = Colors.withAlpha(chunkColor.get(), alpha.getInt());
        double y = boxY.get();
        double h = boxH.get();
        Set<ChunkPos> cells = new HashSet<>(growthCells);
        for (SusRegion region : cachedRegions) {
            for (int cx = region.minChunkX(); cx <= region.maxChunkX(); cx++) {
                for (int cz = region.minChunkZ(); cz <= region.maxChunkZ(); cz++) {
                    cells.add(new ChunkPos(cx, cz));
                }
            }
        }
        for (ChunkPos cp : cells) {
            chunkBox(b, ps, cam, cp, y, h, c);
            if (tracers.get()) tracerTo(b, ps, cam, cp.getMinBlockX() + 8, y + h / 2, cp.getMinBlockZ() + 8, c);
        }
    }

    private record Part(int hits, Set<BlockPos> cluster, int budding) {
        static final Part NONE = new Part(0, null, 0);
        static final Part RUINED = new Part(0, null, 0);
    }

    private record Raw(Part standard, Part light) {
    }

    private record GeodeStructure(int minCx, int maxCx, int minCz, int maxCz, List<ChunkPos> chunks, boolean isGrown) {
        int centerCx() {
            return Math.round((minCx + maxCx) / 2.0F);
        }

        int centerCz() {
            return Math.round((minCz + maxCz) / 2.0F);
        }
    }

    private record SusRegion(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
    }
}
