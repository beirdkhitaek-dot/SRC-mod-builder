package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.Colors;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/**
 * Amethyst ESP, ported from Gooba-Build-V3's AmethystEsp + AmethystLeakScan (ru.avdeeeeeva.module.impl.donut).
 * Finds amethyst geodes: visible clusters, the likely spot a cluster would grow if it had light (a
 * "leak"), and chunks whose block data still lists an amethyst bud that isn't actually visible anywhere
 * (a palette leak — the chunk was generated with a geode that is now hidden/edited).
 */
public class AmethystEspModule extends ChuklVisualModule {
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 64;
    private static final int MAX_HITS_PER_CHUNK = 9000;
    private static final int[][] NEIGHBORS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    public final SliderSetting sensitivity = addSetting(new SliderSetting("Sensitivity", "Hits needed in a chunk before it counts. Lower finds more", 25, 1, 100, 1));
    public final BooleanSetting leakScan = addSetting(new BooleanSetting("Leak Scan", "Also look for hidden geodes the light gives away (slower, finds more)", true));
    public final BooleanSetting highlightClusters = addSetting(new BooleanSetting("Highlight Clusters", "Draw a box on every found amethyst block", true));
    public final ColorSetting clusterColor = addSetting(new ColorSetting("Cluster Color", "Color of the per-block boxes", 0xFFC75AFF));
    public final SliderSetting clusterAlpha = addSetting(new SliderSetting("Cluster Alpha", "Opacity of the per-block boxes", 80, 0, 255, 1));
    public final SliderSetting chunkAlpha = addSetting(new SliderSetting("Chunk Alpha", "Opacity of the flagged-chunk floor marker", 255, 0, 255, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Show Tracers", "Draw a line to each flagged chunk", false));
    public final BooleanSetting chatAlert = addSetting(new BooleanSetting("Chat Alert", "Tell me in chat when a new geode is found", true));

    private final Map<Long, Integer> detectedChunks = new ConcurrentHashMap<>();
    private final Map<Long, Set<BlockPos>> clusterPositions = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private final Map<Long, Long> lastScan = newScanMap();

    public AmethystEspModule() {
        super("Amethyst ESP", "Finds amethyst geodes, visible or hidden, and marks their chunk");
        clusterColor.visibleWhen(highlightClusters::get);
        clusterAlpha.visibleWhen(highlightClusters::get);
    }

    @Override
    protected void onEnable() {
        detectedChunks.clear();
        clusterPositions.clear();
        notified.clear();
        lastScan.clear();
    }

    @Override
    public void onTick() {
        var mc = mc();
        int r = Math.max(2, mc.options.getEffectiveRenderDistance());
        scan(lastScan, r, 3000, this::scanChunk);
    }

    private static boolean isBud(BlockState s) {
        return s.is(Blocks.SMALL_AMETHYST_BUD) || s.is(Blocks.MEDIUM_AMETHYST_BUD) || s.is(Blocks.LARGE_AMETHYST_BUD);
    }

    private static boolean isGeode(BlockState s) {
        return s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST);
    }

    private static boolean isCluster(BlockState s) {
        return s.is(Blocks.AMETHYST_CLUSTER) || s.is(Blocks.LARGE_AMETHYST_BUD);
    }

    private void scanChunk(ChunkPos cp, LevelChunk chunk) {
        Set<BlockPos> hits = realClusters(chunk);
        if (hits.size() < MAX_HITS_PER_CHUNK) {
            hits.addAll(scanClusterHits(chunk));
        }
        boolean leaked = false;
        if (leakScan.get()) {
            if (hits.size() < MAX_HITS_PER_CHUNK) {
                hiddenBuds(chunk, hits, MAX_HITS_PER_CHUNK);
            }
            BlockPos leak = paletteLeak(chunk);
            if (leak != null) {
                hits.add(leak);
                leaked = true;
            }
        }
        long key = cp.toLong();
        int count = hits.size();
        if (count < sensitivity.getInt() && !leaked) {
            clusterPositions.remove(key);
            detectedChunks.remove(key);
        } else {
            clusterPositions.put(key, hits);
            Integer old = detectedChunks.put(key, count);
            if (old == null && chatAlert.get() && notified.add(key)) {
                chat(count + (count == 1 ? " cluster" : " clusters") + " at " + (cp.getMinBlockX() + 8) + " " + (cp.getMinBlockZ() + 8));
            }
        }
    }

    /** Every block that is actually, visibly an amethyst cluster. */
    private Set<BlockPos> realClusters(LevelChunk chunk) {
        Set<BlockPos> hits = new HashSet<>();
        ChunkPos cp = chunk.getPos();
        LevelChunkSection[] sections = chunk.getSections();
        int bottomY = chunk.getMinY();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            int sectionY = bottomY + (i << 4);
            if (section == null || section.hasOnlyAir() || sectionY > MAX_Y || sectionY + 15 < MIN_Y
                    || !section.maybeHas(AmethystEspModule::isCluster)) {
                continue;
            }
            for (int ly = 0; ly < 16; ly++) {
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        if (isCluster(section.getBlockState(lx, ly, lz))) {
                            hits.add(new BlockPos(cp.getMinBlockX() + lx, sectionY + ly, cp.getMinBlockZ() + lz));
                        }
                    }
                }
            }
        }
        return hits;
    }

    /** The average position of the budding-amethyst/amethyst-block core, i.e. the geode's middle. */
    private BlockPos findGeodeCenter(LevelChunk chunk) {
        long sx = 0, sy = 0, sz = 0;
        int count = 0;
        ChunkPos cp = chunk.getPos();
        LevelChunkSection[] sections = chunk.getSections();
        int bottomY = chunk.getMinY();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            int sectionY = bottomY + (i << 4);
            if (section == null || section.hasOnlyAir() || sectionY > MAX_Y || sectionY + 15 < MIN_Y
                    || !section.maybeHas(AmethystEspModule::isGeode)) {
                continue;
            }
            for (int ly = 0; ly < 16; ly++) {
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        if (isGeode(section.getBlockState(lx, ly, lz))) {
                            sx += cp.getMinBlockX() + lx;
                            sy += sectionY + ly;
                            sz += cp.getMinBlockZ() + lz;
                            count++;
                        }
                    }
                }
            }
        }
        return count == 0 ? null : new BlockPos((int) (sx / count), (int) (sy / count), (int) (sz / count));
    }

    /**
     * Around the geode's center, finds dark air pockets right next to a lit opening: a bud would grow
     * here, but the light that would normally reach it is blocked, so nothing is visible yet.
     */
    private Set<BlockPos> scanClusterHits(LevelChunk chunk) {
        Set<BlockPos> hits = new HashSet<>();
        BlockPos center = findGeodeCenter(chunk);
        Level level = mc().level;
        if (center == null || level == null) {
            return hits;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nb2 = new BlockPos.MutableBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!(state.isAir() || state.is(Blocks.AMETHYST_CLUSTER)) || level.getBrightness(LightLayer.BLOCK, pos) != 0) {
                        continue;
                    }
                    boolean tooLit = false;
                    int qx = Integer.MIN_VALUE, qy = 0, qz = 0;
                    for (int[] d : NEIGHBORS) {
                        nb.set(pos.getX() + d[0], pos.getY() + d[1], pos.getZ() + d[2]);
                        int light = level.getBrightness(LightLayer.BLOCK, nb);
                        if (light > 4) {
                            tooLit = true;
                            break;
                        }
                        if (qx == Integer.MIN_VALUE && light == 4 && level.getBlockState(nb).isAir()) {
                            qx = nb.getX();
                            qy = nb.getY();
                            qz = nb.getZ();
                        }
                    }
                    if (tooLit || qx == Integer.MIN_VALUE) {
                        continue;
                    }
                    boolean neighborTooLit = false;
                    for (int[] d : NEIGHBORS) {
                        nb2.set(qx + d[0], qy + d[1], qz + d[2]);
                        if (level.getBrightness(LightLayer.BLOCK, nb2) > 4) {
                            neighborTooLit = true;
                            break;
                        }
                    }
                    if (!neighborTooLit) {
                        hits.add(pos.immutable());
                        if (hits.size() >= MAX_HITS_PER_CHUNK) {
                            return hits;
                        }
                    }
                }
            }
        }
        return hits;
    }

    /** Dark pockets anywhere in the chunk that touch a geode block, found from block light alone. */
    private void hiddenBuds(LevelChunk chunk, Set<BlockPos> out, int limit) {
        Level level = mc().level;
        if (level == null) {
            return;
        }
        LevelChunkSection[] sections = chunk.getSections();
        ChunkPos cp = chunk.getPos();
        int bottomY = chunk.getMinY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            int baseY = bottomY + (i << 4);
            if (section == null || section.hasOnlyAir() || !section.maybeHas(AmethystEspModule::isGeode)) {
                continue;
            }
            for (int ly = 0; ly < 16; ly++) {
                int y = baseY + ly;
                if (y < MIN_Y || y > MAX_Y) {
                    continue;
                }
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        BlockState state = section.getBlockState(lx, ly, lz);
                        if (state.getLightEmission(level, pos) > 0) {
                            continue;
                        }
                        int x = cp.getMinBlockX() + lx;
                        int z = cp.getMinBlockZ() + lz;
                        pos.set(x, y, z);
                        int value = level.getBrightness(LightLayer.BLOCK, pos);
                        int brightest = brightestAround(level, pos, nb);
                        boolean open = state.isAir() || state.is(Blocks.AMETHYST_CLUSTER) || !state.getFluidState().isEmpty();
                        boolean match;
                        if (value == 0) {
                            match = (brightest == 3 || brightest == 4) && open && touchesGeode(level, pos, nb)
                                    && litOpening(level, pos, nb, brightest);
                        } else {
                            match = isBudLight(value) && brightest < value && touchesGeode(level, pos, nb)
                                    && (value != 4 || !besideDarkOpening(level, pos, nb));
                        }
                        if (match) {
                            out.add(pos.immutable());
                            if (out.size() >= limit) {
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isBudLight(int light) {
        return light == 1 || light == 2 || light == 4 || light == 5;
    }

    private static boolean isOpen(Level level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.is(Blocks.AMETHYST_CLUSTER) || s.is(Blocks.WATER);
    }

    private static int brightestAround(Level level, BlockPos pos, BlockPos.MutableBlockPos nb) {
        int best = 0;
        for (int[] d : NEIGHBORS) {
            nb.set(pos.getX() + d[0], pos.getY() + d[1], pos.getZ() + d[2]);
            best = Math.max(best, level.getBrightness(LightLayer.BLOCK, nb));
        }
        return best;
    }

    private static boolean litOpening(Level level, BlockPos pos, BlockPos.MutableBlockPos nb, int brightest) {
        for (Direction d : Direction.values()) {
            nb.setWithOffset(pos, d);
            if (level.getBrightness(LightLayer.BLOCK, nb) == brightest && isOpen(level, nb)) {
                return true;
            }
        }
        return false;
    }

    private static boolean besideDarkOpening(Level level, BlockPos pos, BlockPos.MutableBlockPos nb) {
        for (Direction d : Direction.values()) {
            nb.setWithOffset(pos, d);
            if (level.getBrightness(LightLayer.BLOCK, nb) == 0 && isOpen(level, nb) && !level.getBlockState(nb).is(Blocks.VOID_AIR)) {
                return true;
            }
        }
        return false;
    }

    private static boolean touchesGeode(Level level, BlockPos pos, BlockPos.MutableBlockPos nb) {
        for (Direction d : Direction.values()) {
            nb.setWithOffset(pos, d);
            if (isGeode(level.getBlockState(nb))) {
                return true;
            }
        }
        return false;
    }

    /**
     * A section whose data still lists an amethyst bud in its palette, but no bud is actually visible
     * anywhere in it — the chunk was generated with a geode that later got hidden or partly edited.
     */
    private BlockPos paletteLeak(LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        int bottomY = chunk.getMinY();
        ChunkPos cp = chunk.getPos();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            int sectionY = bottomY + (i << 4);
            if (section == null || sectionY > MAX_Y || sectionY + 15 < MIN_Y) {
                continue;
            }
            if (section.maybeHas(AmethystEspModule::isBud) && !hasVisibleBud(section)) {
                BlockPos marker = pickMarker(chunk, section, sectionY, cp);
                return marker != null ? marker : new BlockPos(cp.getMinBlockX() + 8, sectionY + 8, cp.getMinBlockZ() + 8);
            }
        }
        return null;
    }

    private static boolean hasVisibleBud(LevelChunkSection section) {
        for (int ly = 0; ly < 16; ly++) {
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    if (isBud(section.getBlockState(lx, ly, lz))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static BlockPos pickMarker(LevelChunk chunk, LevelChunkSection section, int sectionY, ChunkPos cp) {
        BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    if (!section.getBlockState(lx, ly, lz).isAir()) {
                        continue;
                    }
                    int x = cp.getMinBlockX() + lx;
                    int y = sectionY + ly;
                    int z = cp.getMinBlockZ() + lz;
                    for (Direction d : Direction.values()) {
                        int nx = x + d.getStepX();
                        int nz = z + d.getStepZ();
                        if ((nx >> 4) == cp.x && (nz >> 4) == cp.z
                                && isGeode(chunk.getBlockState(nb.set(nx, y + d.getStepY(), nz)))) {
                            int score = scatter(x, y, z);
                            if (score < bestScore) {
                                bestScore = score;
                                best = new BlockPos(x, y, z);
                            }
                            break;
                        }
                    }
                }
            }
        }
        return best;
    }

    private static int scatter(int x, int y, int z) {
        long h = x * -7046029254386353131L ^ y * -4417276706812531889L ^ z * 1609587929392839161L;
        h ^= h >>> 29;
        h *= -4658895280553007687L;
        h ^= h >>> 32;
        return (int) Math.floorMod(h, 100L);
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        if (detectedChunks.isEmpty()) {
            return;
        }
        int floor = Colors.withAlpha(0xFF9B30FF, chunkAlpha.getInt() / 255.0F);
        int clusterFill = Colors.withAlpha(clusterColor.get(), clusterAlpha.getInt() / 255.0F);
        double maxD = Math.pow(mc().options.getEffectiveRenderDistance() * 16.0 + 16.0, 2);
        for (long key : detectedChunks.keySet()) {
            ChunkPos cp = new ChunkPos(key);
            box(b, ps, cam, cp.getMinBlockX(), 60.0, cp.getMinBlockZ(), cp.getMinBlockX() + 16.0, 60.05, cp.getMinBlockZ() + 16.0, floor, 1.4F);
            if (tracers.get()) {
                tracerTo(b, ps, cam, cp.getMinBlockX() + 8, 60.0, cp.getMinBlockZ() + 8, floor);
            }
        }
        if (highlightClusters.get()) {
            int shown = 0;
            for (Set<BlockPos> hits : clusterPositions.values()) {
                for (BlockPos p : hits) {
                    if (shown++ >= 2000) {
                        return;
                    }
                    if (p.distToCenterSqr(cam.x, cam.y, cam.z) <= maxD) {
                        block(b, ps, cam, p, clusterFill);
                    }
                }
            }
        }
    }
}
