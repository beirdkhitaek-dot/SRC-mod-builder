package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.*;
import dev.ferroe.util.Colors;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gooba Sus Chunk Finder v2: a faithful port of Gooba-Build-V3's
 * {@code ru.avdeeeeeva.module.impl.donut.SusChunkV2} (Yarn mappings) to Mojang mappings and
 * Ferroe's module/settings system. Detection order and thresholds match the original: tall
 * seagrass count, light sources near y=0, glow lichen seen by another player, polar bears on
 * ice/snow, then hives/vines/seagrass/grown-flowers as a "normal" catch-all. Runs on the tick
 * thread with a budgeted scan instead of a background executor, which is friendlier on Android.
 */
public class SusChunkV2Module extends ChuklVisualModule {
    private static final int TALL_SEAGRASS_THRESHOLD = 75;
    private static final int SEAGRASS_THRESHOLD = 70;
    private static final int GROWN_FLOWER_THRESHOLD = 6;
    private static final int VINES_THRESHOLD = 150;
    private static final long COOLDOWN_MS = 50_000L;
    private static final long MARKER_ANIMATION_MS = 700L;
    private static final int MIN_MARKER_DISTANCE_SQ = 576; // 24 blocks

    private static final Set<Block> LIGHT_SOURCES = Set.of(
            Blocks.TORCH, Blocks.WALL_TORCH, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH,
            Blocks.LANTERN, Blocks.SOUL_LANTERN, Blocks.GLOWSTONE, Blocks.SHROOMLIGHT,
            Blocks.SEA_LANTERN, Blocks.JACK_O_LANTERN, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE,
            Blocks.REDSTONE_LAMP, Blocks.END_ROD, Blocks.CRYING_OBSIDIAN,
            Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT);

    public final SliderSetting sensitivity = addSetting(new SliderSetting("Sens", "1 = strict, 5 = finds more", 3, 1, 5, 1));
    public final BooleanSetting simulationArea = addSetting(new BooleanSetting("Simulation Area", "Outline chunks around each find", true));
    public final SliderSetting simulationRadius = addSetting(new SliderSetting("Simulation Distance", "Chunks around each find to outline", 4, 2, 16, 1));
    public final SliderSetting markerY = addSetting(new SliderSetting("Marker Y", "Y level of the boxes", 63, -64, 320, 1));
    public final ColorSetting gridColor = addSetting(new ColorSetting("Grid Color", "Color of the surrounding area", 0xFFF80909));
    public final SliderSetting areaAlpha = addSetting(new SliderSetting("Area Alpha", "Opacity of the surrounding area", 190, 0, 255, 1));
    public final ColorSetting detectedColor = addSetting(new ColorSetting("Detected Chunk Color", "Color of flagged chunks", 0xFFB80D00));
    public final SliderSetting detectedAlpha = addSetting(new SliderSetting("Detected Chunk Alpha", "Opacity of flagged chunks", 230, 0, 255, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Draw a line to each flagged chunk", false));
    public final ColorSetting markerColor = addSetting(new ColorSetting("Tracer Color", "Color of the tracer line", 0x78FF0000));
    public final BooleanSetting chatAlert = addSetting(new BooleanSetting("Chat Alert", "Tell me in chat when something is found", true));

    private final Map<Long, String> markedChunks = new ConcurrentHashMap<>();
    private final Map<Long, Long> markerCreatedAt = new ConcurrentHashMap<>();
    private final Set<Long> acceptedMarkerChunks = ConcurrentHashMap.newKeySet();
    private final Map<Long, Long> lastScan = newScanMap();
    private long lastMarkTime;
    private int ticks;

    public SusChunkV2Module() {
        super("Sus Chunk Finder v2", "Finds suspicious chunks ported from Gooba-Build-V3");
        simulationRadius.visibleWhen(simulationArea::get);
        gridColor.visibleWhen(simulationArea::get);
        areaAlpha.visibleWhen(simulationArea::get);
        markerColor.visibleWhen(tracers::get);
    }

    @Override
    protected void onEnable() {
        markedChunks.clear();
        markerCreatedAt.clear();
        acceptedMarkerChunks.clear();
        lastScan.clear();
        lastMarkTime = 0L;
    }

    @Override
    public void onTick() {
        var mc = mc();
        if (mc.level == null || mc.player == null) return;
        if (++ticks % 2 != 0) return;

        // Drop markers for chunks that unloaded or emptied out, matching the original's cleanup.
        markedChunks.keySet().removeIf(key -> {
            ChunkPos cp = new ChunkPos(key);
            LevelChunk wc = mc.level.getChunkSource().getChunkNow(cp.x, cp.z);
            return wc == null;
        });
        markerCreatedAt.keySet().removeIf(k -> !markedChunks.containsKey(k));

        float evidence = 1.0F + (sensitivity.getFloat() - 3.0F) * 0.2F;
        int tallSeagrassNeed = Math.round(TALL_SEAGRASS_THRESHOLD * evidence);
        int seagrassNeed = Math.round(SEAGRASS_THRESHOLD * evidence);
        int flowersNeed = Math.round(GROWN_FLOWER_THRESHOLD * evidence);
        int vinesNeed = Math.round(VINES_THRESHOLD * evidence);

        scan(lastScan, 3, 2000, (cp, chunk) -> {
            if (!hasMinimumMarkerDistance(cp)) return;

            int tallSeagrass = countTallSeagrass(chunk, tallSeagrassNeed);
            if (tallSeagrass >= tallSeagrassNeed) {
                applyDetection(cp, "tall_seagrass");
                return;
            }

            if (hasLightNearSeaLevel(chunk)) {
                applyDetection(cp, "light");
                return;
            }

            if (hasGlowLichenSeenByOther(cp, chunk)) {
                applyDetection(cp, "glow_lichen");
                return;
            }

            ChunkPos polarBear = checkPolarBears(cp);
            if (polarBear != null) {
                applyDetection(polarBear, "polar_bear");
                return;
            }

            if (System.currentTimeMillis() - lastMarkTime < COOLDOWN_MS) return;
            if (hasHive(chunk) || hasVines(chunk, vinesNeed) || hasSeaOrFlowers(chunk, seagrassNeed, flowersNeed)) {
                applyDetection(cp, "normal");
            }
        });
    }

    private void applyDetection(ChunkPos cp, String type) {
        long key = cp.toLong();
        if (!hasMinimumMarkerDistance(cp)) return;
        acceptedMarkerChunks.add(key);
        if (!"growth".equals(type)) lastMarkTime = System.currentTimeMillis();
        markedChunks.put(key, type);
        markerCreatedAt.put(key, System.currentTimeMillis());
        if (chatAlert.get()) {
            chat(String.format("Detected %s at chunk [%d, %d] (X: %d, Z: %d)",
                    type, cp.x, cp.z, cp.getMinBlockX(), cp.getMinBlockZ()));
        }
    }

    private boolean hasMinimumMarkerDistance(ChunkPos candidate) {
        for (long packed : acceptedMarkerChunks) {
            long dx = candidate.x - (int) packed;
            long dz = candidate.z - (int) (packed >> 32);
            if (dx * dx + dz * dz < MIN_MARKER_DISTANCE_SQ) return false;
        }
        return true;
    }

    private static int countTallSeagrass(LevelChunk chunk, int stopAt) {
        int count = 0;
        for (LevelChunkSection section : chunk.getSections()) {
            if (section == null || section.hasOnlyAir()) continue;
            if (!section.maybeHas(bs -> bs.is(Blocks.TALL_SEAGRASS))) continue;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) for (int ly = 0; ly < 16; ly++) {
                if (section.getBlockState(lx, ly, lz).is(Blocks.TALL_SEAGRASS)) {
                    if (++count >= stopAt) return count;
                }
            }
        }
        return count;
    }

    private static boolean hasLightNearSeaLevel(LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        int minY = chunk.getMinY();
        for (int si = 0; si < sections.length; si++) {
            int sectionBottomY = minY + si * 16;
            if (sectionBottomY > 1 || sectionBottomY + 16 < -1) continue;
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir()) continue;
            if (!section.maybeHas(bs -> LIGHT_SOURCES.contains(bs.getBlock()))) continue;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) for (int ly = 0; ly < 16; ly++) {
                int worldY = sectionBottomY + ly;
                if (worldY >= -1 && worldY <= 1 && LIGHT_SOURCES.contains(section.getBlockState(lx, ly, lz).getBlock())) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasGlowLichenSeenByOther(ChunkPos cp, LevelChunk chunk) {
        var mc = mc();
        if (mc.level == null || mc.player == null) return false;
        var center = mc.player.chunkPosition();
        if (Math.abs(cp.x - center.x) > 7 || Math.abs(cp.z - center.z) > 7) return false;
        LevelChunkSection[] sections = chunk.getSections();
        int minY = chunk.getMinY();
        for (int si = 0; si < sections.length; si++) {
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir()) continue;
            if (!section.maybeHas(bs -> bs.is(Blocks.GLOW_LICHEN))) continue;
            int sectionBottomY = minY + si * 16;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) for (int ly = 0; ly < 16; ly++) {
                if (!section.getBlockState(lx, ly, lz).is(Blocks.GLOW_LICHEN)) continue;
                double lichenX = cp.getMinBlockX() + lx + 0.5;
                double lichenY = sectionBottomY + ly;
                double lichenZ = cp.getMinBlockZ() + lz + 0.5;
                for (var p : mc.level.players()) {
                    if (p == mc.player) continue;
                    double dx = p.getX() - lichenX;
                    double dz = p.getZ() - lichenZ;
                    if (dx * dx + dz * dz <= 12544.0) return true;
                }
            }
        }
        return false;
    }

    private ChunkPos checkPolarBears(ChunkPos cp) {
        var mc = mc();
        if (mc.level == null || mc.player == null) return null;
        AABB searchBox = new AABB(cp.getMinBlockX(), -64, cp.getMinBlockZ(), cp.getMaxBlockX() + 1, 320, cp.getMaxBlockZ() + 1);
        var bears = mc.level.getEntitiesOfClass(PolarBear.class, searchBox, PolarBear::isAlive);
        if (bears.size() < 2) return null;
        for (var bear : bears) {
            BlockPos pos = bear.blockPosition();
            int iceCount = 0;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                Block b = mc.level.getBlockState(pos.offset(dx, 0, dz)).getBlock();
                if (b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE
                        || b == Blocks.SNOW_BLOCK || b == Blocks.POWDER_SNOW) {
                    iceCount++;
                }
            }
            if (iceCount >= 5) return new ChunkPos(pos);
        }
        return null;
    }

    private static boolean hasHive(LevelChunk chunk) {
        for (var entry : chunk.getBlockEntities().entrySet()) {
            BlockState state = chunk.getBlockState(entry.getKey());
            if ((state.is(Blocks.BEEHIVE) || state.is(Blocks.BEE_NEST))
                    && entry.getValue() instanceof BeehiveBlockEntity hive
                    && hive.getOccupantCount() > 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasVines(LevelChunk chunk, int need) {
        int count = 0;
        for (LevelChunkSection section : chunk.getSections()) {
            if (section == null || section.hasOnlyAir()) continue;
            if (!section.maybeHas(bs -> bs.is(Blocks.VINE))) continue;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) for (int ly = 0; ly < 16; ly++) {
                if (section.getBlockState(lx, ly, lz).is(Blocks.VINE)) {
                    if (++count >= need) return true;
                }
            }
        }
        return false;
    }

    private static boolean hasSeaOrFlowers(LevelChunk chunk, int seagrassNeed, int flowersNeed) {
        LevelChunkSection[] sections = chunk.getSections();
        int minY = chunk.getMinY();
        int seaCount = 0;
        int flowerCount = 0;
        for (int si = 0; si < sections.length && minY + si * 16 <= 16; si++) {
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir()) continue;
            if (!section.maybeHas(bs -> bs.is(Blocks.SEAGRASS) || bs.is(Blocks.TALL_SEAGRASS) || bs.is(BlockTags.FLOWERS))) continue;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) for (int ly = 0; ly < 16; ly++) {
                BlockState bs = section.getBlockState(lx, ly, lz);
                if (bs.is(Blocks.SEAGRASS) || bs.is(Blocks.TALL_SEAGRASS)) {
                    if (++seaCount >= seagrassNeed) return true;
                } else if (bs.is(BlockTags.FLOWERS)) {
                    if (++flowerCount >= flowersNeed) return true;
                }
            }
        }
        return false;
    }

    private float markerFade(long chunkKey, long now) {
        long created = markerCreatedAt.getOrDefault(chunkKey, now);
        float progress = Math.clamp((float) (now - created) / MARKER_ANIMATION_MS, 0.0F, 1.0F);
        float remaining = 1.0F - progress;
        return 1.0F - remaining * remaining * remaining;
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        if (markedChunks.isEmpty()) return;
        double y = markerY.get();
        long now = System.currentTimeMillis();
        int areaAlphaInt = areaAlpha.getInt();
        int detectedAlphaInt = detectedAlpha.getInt();
        int radius = simulationArea.get() ? simulationRadius.getInt() : 0;

        for (var entry : markedChunks.entrySet()) {
            ChunkPos cp = new ChunkPos(entry.getKey());
            float fade = markerFade(entry.getKey(), now);

            if (radius > 0 && areaAlphaInt > 0) {
                int areaColor = Colors.withAlpha(gridColor.get(), areaAlphaInt * fade / 255.0F);
                box(b, ps, cam,
                        cp.getMinBlockX() - radius * 16.0, y, cp.getMinBlockZ() - radius * 16.0,
                        cp.getMinBlockX() + (radius + 1) * 16.0, y + 0.5, cp.getMinBlockZ() + (radius + 1) * 16.0,
                        areaColor, 1.4F);
            }

            if (detectedAlphaInt > 0) {
                int detColor = Colors.withAlpha(detectedColor.get(), detectedAlphaInt * fade / 255.0F);
                chunkBox(b, ps, cam, cp, y + 0.03, 1.0, detColor);
            }

            if (tracers.get()) {
                tracerTo(b, ps, cam, cp.getMinBlockX() + 8, y, cp.getMinBlockZ() + 8, markerColor.get());
            }
        }
    }
}
