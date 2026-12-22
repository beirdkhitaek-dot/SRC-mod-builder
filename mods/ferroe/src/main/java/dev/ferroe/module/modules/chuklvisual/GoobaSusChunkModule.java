package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.*;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/** Gooba Sus Chunk Finder: sus chunks + amethyst-leak ESP + block-light cluster ESP (geode cavities). */
public class GoobaSusChunkModule extends ChuklVisualModule {
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 64;
    private static final int[][] NB = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    public final SliderSetting sensitivity = addSetting(new SliderSetting("Sensitivity", "Lower finds more", 5, 1, 20, 1));
    public final SliderSetting radius = addSetting(new SliderSetting("Scan Radius", "Chunks around you to scan", 6, 2, 12, 1));
    public final BooleanSetting chat = addSetting(new BooleanSetting("Chat Alerts", "Tell me in chat when something is found", true));
    public final BooleanSetting espLeak = addSetting(new BooleanSetting("Amethyst Leaks", "Mark hidden amethyst buds", true));
    public final BooleanSetting espLight = addSetting(new BooleanSetting("Light Clusters", "Mark glowing cave spots (geode cavities)", true));
    public final BooleanSetting espChunk = addSetting(new BooleanSetting("Chunk Boxes", "Highlight whole flagged chunks", true));
    public final ColorSetting leakColor = addSetting(new ColorSetting("Leak Color", "Amethyst leak color", 0xFFB450FF));
    public final ColorSetting lightColor = addSetting(new ColorSetting("Light Color", "Light cluster color", 0xFFFFDC3C));
    public final ColorSetting chunkColor = addSetting(new ColorSetting("Chunk Color", "Flagged chunk color", 0xFFFF3C3C));
    public final SliderSetting boxY = addSetting(new SliderSetting("Box Level", "Y level of chunk boxes", 63, -64, 320, 1));
    public final SliderSetting boxH = addSetting(new SliderSetting("Box Size", "Height of chunk boxes", 8, 1, 64, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Draw a line to each flagged chunk", false));

    private final Map<Long, Integer> flagged = new ConcurrentHashMap<>();
    private final Map<Long, List<BlockPos>> leaks = new ConcurrentHashMap<>();
    private final Map<Long, List<BlockPos>> lightHits = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private final Map<Long, Long> lastScan = newScanMap();
    private int ticks;

    public GoobaSusChunkModule() {
        super("Gooba Sus Chunk Finder", "Sus chunks plus amethyst-leak and glowing-cave markers");
        leakColor.visibleWhen(espLeak::get);
        lightColor.visibleWhen(espLight::get);
    }

    @Override
    protected void onEnable() {
        flagged.clear();
        leaks.clear();
        lightHits.clear();
        notified.clear();
        lastScan.clear();
    }

    @Override
    public void onTick() {
        var mc = mc();
        if (mc.level == null || mc.player == null || ++ticks % 2 != 0) return;
        int r = radius.getInt();
        scan(lastScan, r, 3000, this::scanChunk);
        int pcx = mc.player.blockPosition().getX() >> 4;
        int pcz = mc.player.blockPosition().getZ() >> 4;
        java.util.function.LongPredicate gone = k -> {
            ChunkPos p = new ChunkPos(k);
            return Math.abs(p.x - pcx) > r + 1 || Math.abs(p.z - pcz) > r + 1;
        };
        flagged.keySet().removeIf(gone::test);
        leaks.keySet().removeIf(gone::test);
        lightHits.keySet().removeIf(gone::test);
    }

    private void scanChunk(ChunkPos cp, LevelChunk chunk) {
        long key = cp.toLong();
        List<BlockPos> lk = new ArrayList<>();
        List<BlockPos> lt = new ArrayList<>();
        scanLeak(chunk, lk);
        int lightCount = scanLight(cp, chunk, lt);
        int total = growth(cp, chunk) + lightCount * 2 + lk.size() * 3;
        if (espLeak.get() && !lk.isEmpty()) leaks.put(key, lk); else leaks.remove(key);
        if (espLight.get() && !lt.isEmpty()) lightHits.put(key, lt); else lightHits.remove(key);
        int threshold = Math.max(6, 28 - sensitivity.getInt());
        if (total >= threshold || lightCount >= 6 || lk.size() >= 3) {
            flagged.put(key, total);
            if (chat.get() && notified.add(key)) {
                chat("Sus chunk at " + (cp.getMinBlockX() + 8) + " " + (cp.getMinBlockZ() + 8)
                        + " (score " + total + ", light " + lightCount + ", leaks " + lk.size() + ")");
            }
        } else {
            flagged.remove(key);
        }
    }

    private static boolean isAmethyst(BlockState st) {
        Block b = st.getBlock();
        return b == Blocks.AMETHYST_CLUSTER || b == Blocks.BUDDING_AMETHYST || b == Blocks.SMALL_AMETHYST_BUD
                || b == Blocks.MEDIUM_AMETHYST_BUD || b == Blocks.LARGE_AMETHYST_BUD || b == Blocks.AMETHYST_BLOCK;
    }

    private void scanLeak(LevelChunk chunk, List<BlockPos> out) {
        var level = mc().level;
        LevelChunkSection[] sections = chunk.getSections();
        ChunkPos pos = chunk.getPos();
        int bottom = chunk.getMinY();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int si = 0; si < sections.length && out.size() < 48; si++) {
            LevelChunkSection sec = sections[si];
            if (sec == null || sec.hasOnlyAir()) continue;
            int sy = bottom + (si << 4);
            if (sy > MAX_Y || sy + 15 < MIN_Y || !sec.maybeHas(GoobaSusChunkModule::isAmethyst)) continue;
            for (int ly = 0; ly < 16 && out.size() < 48; ly++) {
                int y = sy + ly;
                if (y < MIN_Y || y > MAX_Y) continue;
                for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
                    if (!isAmethyst(sec.getBlockState(lx, ly, lz))) continue;
                    m.set(pos.getMinBlockX() + lx, y, pos.getMinBlockZ() + lz);
                    int bl = level.getBrightness(LightLayer.BLOCK, m);
                    boolean open = false;
                    for (Direction d : Direction.values()) {
                        BlockState ns = level.getBlockState(m.relative(d));
                        if (ns.isAir() || !ns.getFluidState().isEmpty()) {
                            open = true;
                            break;
                        }
                    }
                    if (open || (bl >= 1 && bl <= 7)) out.add(m.immutable());
                    if (out.size() >= 48) return;
                }
            }
        }
    }

    private int scanLight(ChunkPos cp, LevelChunk chunk, List<BlockPos> out) {
        var level = mc().level;
        LevelChunkSection[] sections = chunk.getSections();
        int bottom = chunk.getMinY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
        List<BlockPos> cand = new ArrayList<>();
        Set<Long> bright = new HashSet<>();
        for (int si = 0; si < sections.length; si++) {
            LevelChunkSection sec = sections[si];
            if (sec == null || sec.hasOnlyAir()) continue;
            int sy = bottom + (si << 4);
            if (sy > MAX_Y || sy + 15 < MIN_Y) continue;
            if (sec.maybeHas(s -> s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CRYING_OBSIDIAN))) return 0;
            for (int ly = 0; ly < 16; ly++) {
                int y = sy + ly;
                if (y < MIN_Y || y > MAX_Y) continue;
                for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
                    BlockState st = sec.getBlockState(lx, ly, lz);
                    if (!(st.isAir() || !st.getFluidState().isEmpty() || st.is(Blocks.AMETHYST_CLUSTER))) continue;
                    pos.set(cp.getMinBlockX() + lx, y, cp.getMinBlockZ() + lz);
                    int light = level.getBrightness(LightLayer.BLOCK, pos);
                    if (light >= 6) {
                        bright.add((((long) (pos.getX() >> 3)) << 32) | ((pos.getZ() >> 3) & 0xffffffffL));
                        continue;
                    }
                    if (light < 3 || light > 5) continue;
                    boolean ruined = false;
                    boolean localMax = true;
                    for (int[] d : NB) {
                        nb.set(pos.getX() + d[0], pos.getY() + d[1], pos.getZ() + d[2]);
                        BlockState ns = level.getBlockState(nb);
                        if (ns.is(Blocks.MAGMA_BLOCK) || ns.is(Blocks.CRYING_OBSIDIAN)) {
                            ruined = true;
                            break;
                        }
                        int nl = level.getBrightness(LightLayer.BLOCK, nb);
                        if (nl >= 6 || nl > light) localMax = false;
                    }
                    if (!ruined && localMax) cand.add(pos.immutable());
                }
            }
        }
        for (BlockPos p : cand) {
            long sec = (((long) (p.getX() >> 3)) << 32) | ((p.getZ() >> 3) & 0xffffffffL);
            if (!bright.contains(sec)) out.add(p);
        }
        if (out.size() < 6) {
            int n = out.size();
            out.clear();
            return n;
        }
        return out.size();
    }

    private int growth(ChunkPos cp, LevelChunk chunk) {
        int score = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int minY = Math.max(chunk.getMinY(), MIN_Y);
        int maxY = Math.min(chunk.getMaxY(), MAX_Y);
        for (int x = 0; x < 16; x += 2) for (int z = 0; z < 16; z += 2) for (int y = minY; y < maxY; y += 2) {
            m.set(cp.getMinBlockX() + x, y, cp.getMinBlockZ() + z);
            Block b = chunk.getBlockState(m).getBlock();
            if (b == Blocks.AMETHYST_CLUSTER || b == Blocks.BUDDING_AMETHYST) score += 3;
            else if (b == Blocks.KELP || b == Blocks.KELP_PLANT || b == Blocks.BAMBOO) score += 1;
            else if (b == Blocks.CAVE_VINES || b == Blocks.CAVE_VINES_PLANT) score += 2;
            else if (b == Blocks.BEE_NEST || b == Blocks.BEEHIVE) score += 8;
            else if (b == Blocks.CHEST || b == Blocks.BARREL || b == Blocks.HOPPER) score += 5;
        }
        return score;
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        if (espChunk.get()) {
            int c = Colors.withAlpha(chunkColor.get(), 0.85F);
            double y = boxY.get();
            double h = boxH.get();
            for (long key : flagged.keySet()) {
                ChunkPos cp = new ChunkPos(key);
                chunkBox(b, ps, cam, cp, y, h, c);
                if (tracers.get()) tracerTo(b, ps, cam, cp.getMinBlockX() + 8, y + h / 2, cp.getMinBlockZ() + 8, c);
            }
        }
        if (espLeak.get()) {
            int c = Colors.withAlpha(leakColor.get(), 0.85F);
            for (List<BlockPos> l : leaks.values()) for (BlockPos p : l) block(b, ps, cam, p, c);
        }
        if (espLight.get()) {
            int c = Colors.withAlpha(lightColor.get(), 0.85F);
            for (List<BlockPos> l : lightHits.values()) for (BlockPos p : l) block(b, ps, cam, p, c);
        }
    }
}
