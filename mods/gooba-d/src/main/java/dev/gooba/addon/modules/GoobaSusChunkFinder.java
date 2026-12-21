package dev.gooba.addon.modules;

import dev.gooba.addon.GoobaDAddon;
import dev.gooba.addon.util.ScanBudget;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gooba Sus Chunk Finder
 * - Chunk highlights for sus / growth evidence
 * - ESP for amethyst-leak markers (hidden buds / palette leaks)
 * - ESP for block-light cluster hits (geode-cavity style light maxima)
 */
public class GoobaSusChunkFinder extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgEsp = settings.createGroup("ESP");
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Integer> sensitivity = sgGeneral.add(new IntSetting.Builder()
        .name("sensitivity").description("Lower = more flags.")
        .defaultValue(5).min(1).max(20).sliderRange(1, 20).build());

    private final Setting<Integer> scanRadius = sgGeneral.add(new IntSetting.Builder()
        .name("scan-radius").description("Chunk radius around you.")
        .defaultValue(6).min(2).max(12).sliderRange(2, 12).build());

    private final Setting<Boolean> chatNotify = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-notify").defaultValue(true).build());

    // --- ESP toggles (amethyst leak + block-light) ---
    private final Setting<Boolean> espAmethystLeak = sgEsp.add(new BoolSetting.Builder()
        .name("esp-amethyst-leak")
        .description("ESP positions from amethyst leak / hidden bud scan.")
        .defaultValue(true).build());

    private final Setting<Boolean> espBlockLight = sgEsp.add(new BoolSetting.Builder()
        .name("esp-block-light")
        .description("ESP block-light local maxima used for sus geode cavities.")
        .defaultValue(true).build());

    private final Setting<Boolean> espChunkBoxes = sgEsp.add(new BoolSetting.Builder()
        .name("esp-chunk-boxes")
        .description("Highlight whole flagged chunks.")
        .defaultValue(true).build());

    private final Setting<SettingColor> leakColor = sgEsp.add(new ColorSetting.Builder()
        .name("leak-color").description("Amethyst leak ESP colour.")
        .defaultValue(new SettingColor(180, 80, 255, 160)).visible(espAmethystLeak::get).build());

    private final Setting<SettingColor> lightColor = sgEsp.add(new ColorSetting.Builder()
        .name("light-color").description("Block-light hit ESP colour.")
        .defaultValue(new SettingColor(255, 220, 60, 140)).visible(espBlockLight::get).build());

    private final Setting<SettingColor> chunkColor = sgRender.add(new ColorSetting.Builder()
        .name("chunk-color").defaultValue(new SettingColor(255, 60, 60, 70)).build());

    private final Setting<Double> markerY = sgRender.add(new DoubleSetting.Builder()
        .name("chunk-box-y").defaultValue(63).min(-64).max(320).sliderRange(-64, 320).build());

    private final Setting<Double> boxHeight = sgRender.add(new DoubleSetting.Builder()
        .name("chunk-box-height").defaultValue(8).min(1).max(64).sliderRange(1, 64).build());

    private final Setting<Boolean> tracers = sgRender.add(new BoolSetting.Builder()
        .name("tracers").defaultValue(false).build());

    private static final int MIN_Y = -64;
    private static final int MAX_Y = 64;
    private static final int[][] NEIGHBORS = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};

    private final Map<Long, FlaggedChunk> flagged = new ConcurrentHashMap<>();
    private final Map<Long, List<BlockPos>> leakEsp = new ConcurrentHashMap<>();
    private final Map<Long, List<BlockPos>> lightEsp = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private int tick;
    private final Map<Long, Long> lastScan = new HashMap<>();

    public GoobaSusChunkFinder() {
        super(GoobaDAddon.CATEGORY, "gooba-sus-chunk-finder",
            "Sus chunks + ESP for amethyst leak scan and block-light cluster hits.");
    }

    @Override
    public void onActivate() {
        flagged.clear();
        leakEsp.clear();
        lightEsp.clear();
        notified.clear();
        tick = 0;
        lastScan.clear();
    }

    @Override
    public void onDeactivate() {
        flagged.clear();
        leakEsp.clear();
        lightEsp.clear();
        notified.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;
        tick++;
        if (tick % 2 != 0) return;

        ChunkPos center = mc.player.getChunkPos();
        int r = scanRadius.get();
        ScanBudget.run("sus-chunk-finder", lastScan, r, 3000, (cp, chunk) -> scanChunk(cp, chunk, cp.toLong()));

        // forget chunks that are no longer loaded or are too far away
        java.util.function.LongPredicate gone = k -> {
            ChunkPos p = new ChunkPos(k);
            return Math.abs(p.x - center.x) > r || Math.abs(p.z - center.z) > r || !mc.world.getChunkManager().isChunkLoaded(p.x, p.z);
        };
        flagged.keySet().removeIf(k -> gone.test(k));
        leakEsp.keySet().removeIf(k -> gone.test(k));
        lightEsp.keySet().removeIf(k -> gone.test(k));
    }

    private void scanChunk(ChunkPos cp, WorldChunk chunk, long key) {
        List<BlockPos> leaks = new ArrayList<>();
        List<BlockPos> lights = new ArrayList<>();
        int growth = 0;
        int lightHits = 0;

        // --- Amethyst leak / hidden bud style markers ---
        scanAmethystLeak(chunk, leaks);

        // --- Block-light local maxima (geode cavity style) ---
        lightHits = scanBlockLight(cp, chunk, lights);

        // --- Simple growth / player activity score ---
        growth = scoreGrowth(cp, chunk);

        int threshold = Math.max(6, 28 - sensitivity.get());
        int total = growth + lightHits * 2 + leaks.size() * 3;

        if (espAmethystLeak.get()) {
            if (leaks.isEmpty()) leakEsp.remove(key);
            else leakEsp.put(key, leaks);
        } else leakEsp.remove(key);

        if (espBlockLight.get()) {
            if (lights.isEmpty()) lightEsp.remove(key);
            else lightEsp.put(key, lights);
        } else lightEsp.remove(key);

        if (total >= threshold || lightHits >= 6 || leaks.size() >= 3) {
            flagged.put(key, new FlaggedChunk(cp, total, lightHits, leaks.size()));
            if (chatNotify.get() && notified.add(key)) {
                info("Sus @ %d %d | score %d | light %d | leak %d"
                    .formatted(cp.getStartX() + 8, cp.getStartZ() + 8, total, lightHits, leaks.size()));
            }
        } else {
            flagged.remove(key);
        }
    }

    /** Palette / hidden-bud style: amethyst present but not obviously exposed. */
    private void scanAmethystLeak(WorldChunk chunk, List<BlockPos> out) {
        ChunkSection[] sections = chunk.getSectionArray();
        ChunkPos pos = chunk.getPos();
        int bottom = chunk.getBottomY();
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int limit = 48;

        for (int si = 0; si < sections.length; si++) {
            ChunkSection section = sections[si];
            if (section == null || section.isEmpty()) continue;
            int sectionY = bottom + (si << 4);
            if (sectionY > MAX_Y || sectionY + 15 < MIN_Y) continue;

            boolean hasBud = section.hasAny(this::isAmethyst);
            if (!hasBud) continue;

            for (int ly = 0; ly < 16 && out.size() < limit; ly++) {
                int y = sectionY + ly;
                if (y < MIN_Y || y > MAX_Y) continue;
                for (int lx = 0; lx < 16 && out.size() < limit; lx++) {
                    for (int lz = 0; lz < 16 && out.size() < limit; lz++) {
                        BlockState st = section.getBlockState(lx, ly, lz);
                        if (!isAmethyst(st)) continue;
                        mut.set(pos.getStartX() + lx, y, pos.getStartZ() + lz);
                        // "Leak": amethyst next to air / low light opening
                        if (mc.world != null) {
                            int bl = mc.world.getLightLevel(LightType.BLOCK, mut);
                            boolean open = false;
                            for (Direction d : Direction.values()) {
                                BlockPos n = mut.offset(d);
                                BlockState ns = mc.world.getBlockState(n);
                                if (ns.isAir() || !ns.getFluidState().isEmpty()) {
                                    open = true;
                                    break;
                                }
                            }
                            if (open || bl >= 1 && bl <= 7) {
                                out.add(mut.toImmutable());
                            }
                        } else {
                            out.add(mut.toImmutable());
                        }
                    }
                }
            }
        }
    }

    /**
     * Block-light local maxima in mid light (3-5), rejecting ruined portals
     * and positions near light>=6 — same idea as Gooba sus light cluster.
     */
    private int scanBlockLight(ChunkPos cp, WorldChunk chunk, List<BlockPos> out) {
        if (mc.world == null) return 0;
        ChunkSection[] sections = chunk.getSectionArray();
        int bottom = chunk.getBottomY();
        int startX = cp.getStartX();
        int startZ = cp.getStartZ();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        BlockPos.Mutable nb = new BlockPos.Mutable();
        List<BlockPos> candidates = new ArrayList<>();
        Set<Long> bright8 = new HashSet<>();

        for (int si = 0; si < sections.length; si++) {
            ChunkSection section = sections[si];
            if (section == null || section.isEmpty()) continue;
            int sectionY = bottom + (si << 4);
            if (sectionY > MAX_Y || sectionY + 15 < MIN_Y) continue;

            if (section.hasAny(s -> s.isOf(Blocks.MAGMA_BLOCK) || s.isOf(Blocks.CRYING_OBSIDIAN))) {
                return 0; // ruined portal noise
            }

            for (int ly = 0; ly < 16; ly++) {
                int y = sectionY + ly;
                if (y < MIN_Y || y > MAX_Y) continue;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        BlockState st = section.getBlockState(lx, ly, lz);
                        if (!(st.isAir() || !st.getFluidState().isEmpty() || st.isOf(Blocks.AMETHYST_CLUSTER))) {
                            continue;
                        }
                        pos.set(startX + lx, y, startZ + lz);
                        int light = mc.world.getLightLevel(LightType.BLOCK, pos);
                        if (light >= 6) {
                            bright8.add((((long) (pos.getX() >> 3)) << 32) | ((pos.getZ() >> 3) & 0xffffffffL));
                            continue;
                        }
                        if (light < 3 || light > 5) continue;

                        boolean ruined = false;
                        boolean localMax = true;
                        for (int[] d : NEIGHBORS) {
                            nb.set(pos.getX() + d[0], pos.getY() + d[1], pos.getZ() + d[2]);
                            BlockState nbs = mc.world.getBlockState(nb);
                            if (nbs.isOf(Blocks.MAGMA_BLOCK) || nbs.isOf(Blocks.CRYING_OBSIDIAN)) {
                                ruined = true;
                                break;
                            }
                            int nl = mc.world.getLightLevel(LightType.BLOCK, nb);
                            if (nl >= 6 || nl > light) localMax = false;
                        }
                        if (!ruined && localMax) candidates.add(pos.toImmutable());
                    }
                }
            }
        }

        for (BlockPos p : candidates) {
            long sec = (((long) (p.getX() >> 3)) << 32) | ((p.getZ() >> 3) & 0xffffffffL);
            if (!bright8.contains(sec)) out.add(p);
        }

        // Cluster filter: only keep points that have neighbours within ~11 blocks
        if (out.size() < 6) {
            int n = out.size();
            out.clear();
            return n; // still report raw count for scoring if small
        }
        return out.size();
    }

    private int scoreGrowth(ChunkPos cp, WorldChunk chunk) {
        int score = 0;
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int minY = Math.max(chunk.getBottomY(), MIN_Y);
        int maxY = Math.min(chunk.getBottomY() + chunk.countVerticalSections() * 16, MAX_Y);

        for (int x = 0; x < 16; x += 2) {
            for (int z = 0; z < 16; z += 2) {
                for (int y = minY; y < maxY; y += 2) {
                    mut.set(cp.getStartX() + x, y, cp.getStartZ() + z);
                    BlockState st = chunk.getBlockState(mut);
                    Block b = st.getBlock();
                    if (b == Blocks.AMETHYST_CLUSTER || b == Blocks.BUDDING_AMETHYST) score += 3;
                    if (b == Blocks.KELP || b == Blocks.KELP_PLANT) score += 1;
                    if (b == Blocks.CAVE_VINES || b == Blocks.CAVE_VINES_PLANT) score += 2;
                    if (b == Blocks.BAMBOO) score += 1;
                    if (b == Blocks.BEE_NEST || b == Blocks.BEEHIVE) score += 8;
                    if (b == Blocks.CHEST || b == Blocks.BARREL || b == Blocks.HOPPER) score += 5;
                }
            }
        }
        return score;
    }

    private boolean isAmethyst(BlockState st) {
        Block b = st.getBlock();
        return b == Blocks.AMETHYST_CLUSTER || b == Blocks.BUDDING_AMETHYST
            || b == Blocks.SMALL_AMETHYST_BUD || b == Blocks.MEDIUM_AMETHYST_BUD
            || b == Blocks.LARGE_AMETHYST_BUD || b == Blocks.AMETHYST_BLOCK;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;

        // Chunk boxes
        if (espChunkBoxes.get()) {
            Color side = new Color(chunkColor.get());
            Color line = new Color(chunkColor.get());
            line.a = Math.min(255, line.a + 80);
            double y = markerY.get();
            double h = boxHeight.get();
            for (FlaggedChunk fc : flagged.values()) {
                ChunkPos cp = fc.pos;
                Box box = new Box(cp.getStartX(), y, cp.getStartZ(), cp.getStartX() + 16, y + h, cp.getStartZ() + 16);
                event.renderer.box(box, side, line, ShapeMode.Both, 0);
                if (tracers.get()) {
                    event.renderer.line(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
                        cp.getStartX() + 8, y + h / 2, cp.getStartZ() + 8, line);
                }
            }
        }

        // Amethyst leak ESP (block-sized boxes)
        if (espAmethystLeak.get()) {
            Color side = new Color(leakColor.get());
            Color line = new Color(leakColor.get());
            line.a = Math.min(255, line.a + 60);
            for (List<BlockPos> list : leakEsp.values()) {
                for (BlockPos p : list) {
                    event.renderer.box(p, side, line, ShapeMode.Both, 0);
                }
            }
        }

        // Block-light cluster ESP
        if (espBlockLight.get()) {
            Color side = new Color(lightColor.get());
            Color line = new Color(lightColor.get());
            line.a = Math.min(255, line.a + 60);
            for (List<BlockPos> list : lightEsp.values()) {
                for (BlockPos p : list) {
                    event.renderer.box(p, side, line, ShapeMode.Both, 0);
                }
            }
        }
    }

    @Override
    public String getInfoString() {
        return flagged.size() + " | L" + leakEsp.values().stream().mapToInt(List::size).sum()
            + " B" + lightEsp.values().stream().mapToInt(List::size).sum();
    }

    private record FlaggedChunk(ChunkPos pos, int score, int lightHits, int leakHits) {}
}
