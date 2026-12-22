package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.*;
import dev.ferroe.util.Colors;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** Gooba Sus Chunk V2: suspicious chunks (growth, lights, player blocks) plus a simulation-distance area. */
public class SusChunkV2Module extends ChuklVisualModule {
    private static final Set<Block> LIGHTS = Set.of(
            Blocks.TORCH, Blocks.WALL_TORCH, Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH,
            Blocks.LANTERN, Blocks.SOUL_LANTERN, Blocks.GLOWSTONE, Blocks.SHROOMLIGHT,
            Blocks.SEA_LANTERN, Blocks.JACK_O_LANTERN, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE,
            Blocks.REDSTONE_LAMP, Blocks.END_ROD, Blocks.OCHRE_FROGLIGHT,
            Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT);

    public final SliderSetting sensitivity = addSetting(new SliderSetting("Sensitivity", "1 = strict, 5 = finds more", 3, 1, 5, 1));
    public final BooleanSetting growth = addSetting(new BooleanSetting("Plant Growth", "Count plants and amethyst that grew where nobody planted", true));
    public final BooleanSetting lights = addSetting(new BooleanSetting("Light Sources", "Count torches, lanterns and lamps", true));
    public final BooleanSetting area = addSetting(new BooleanSetting("Show Area", "Outline the chunks around each find", true));
    public final SliderSetting areaRadius = addSetting(new SliderSetting("Area Size", "Chunks around each find to outline", 4, 2, 16, 1));
    public final BooleanSetting chat = addSetting(new BooleanSetting("Chat Alerts", "Tell me in chat when something is found", true));
    public final ColorSetting found = addSetting(new ColorSetting("Found Color", "Color of flagged chunks", 0xFFFF3C3C));
    public final ColorSetting areaColor = addSetting(new ColorSetting("Area Color", "Color of the surrounding area", 0xFFFFC832));
    public final SliderSetting markerY = addSetting(new SliderSetting("Box Level", "Y level of the boxes", 63, -64, 320, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Draw a line to each flagged chunk", false));

    private final Map<Long, Integer> marked = new ConcurrentHashMap<>();
    private final Set<Long> alerted = ConcurrentHashMap.newKeySet();
    private final Map<Long, Long> lastScan = newScanMap();
    private int ticks;

    public SusChunkV2Module() {
        super("Sus Chunk Finder v2", "Finds suspicious chunks and outlines the area around them");
        areaRadius.visibleWhen(area::get);
        areaColor.visibleWhen(area::get);
    }

    @Override
    protected void onEnable() {
        marked.clear();
        alerted.clear();
        lastScan.clear();
    }

    @Override
    public void onTick() {
        if (++ticks % 2 != 0) return;
        int need = 12 + (5 - sensitivity.getInt()) * 4;
        scan(lastScan, 3, 4000, (cp, chunk) -> {
            int s = score(cp, chunk);
            if (s >= need) {
                marked.put(cp.toLong(), s);
                if (chat.get() && alerted.add(cp.toLong())) {
                    chat("Sus chunk at " + (cp.x * 16 + 8) + " " + (cp.z * 16 + 8) + " (score " + s + ")");
                }
            }
        });
    }

    private int score(ChunkPos cp, LevelChunk chunk) {
        int score = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int minY = Math.max(chunk.getMinY(), -64);
        int maxY = Math.min(chunk.getMaxY(), 96);
        boolean g = growth.get();
        boolean l = lights.get();
        for (int x = 0; x < 16; x += 2) for (int z = 0; z < 16; z += 2) for (int y = minY; y < maxY; y += 3) {
            m.set(cp.getMinBlockX() + x, y, cp.getMinBlockZ() + z);
            Block b = chunk.getBlockState(m).getBlock();
            if (g) {
                if (b == Blocks.AMETHYST_CLUSTER || b == Blocks.BUDDING_AMETHYST) score += 4;
                else if (b == Blocks.KELP || b == Blocks.KELP_PLANT || b == Blocks.BAMBOO) score += 1;
                else if (b == Blocks.CAVE_VINES || b == Blocks.CAVE_VINES_PLANT) score += 2;
                else if (b == Blocks.BEE_NEST || b == Blocks.BEEHIVE) score += 10;
            }
            if (l && LIGHTS.contains(b)) score += 2;
            if (b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE || b == Blocks.CHEST
                    || b == Blocks.BARREL || b == Blocks.HOPPER || b == Blocks.SHULKER_BOX) score += 6;
        }
        return score;
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        int det = Colors.withAlpha(found.get(), 0.9F);
        int ac = Colors.withAlpha(areaColor.get(), 0.5F);
        double y = markerY.get();
        for (long key : marked.keySet()) {
            ChunkPos cp = new ChunkPos(key);
            chunkBox(b, ps, cam, cp, y, 6.0, det);
            if (tracers.get()) tracerTo(b, ps, cam, cp.getMinBlockX() + 8, y + 3, cp.getMinBlockZ() + 8, det);
        }
        if (area.get()) {
            Set<Long> drawn = new HashSet<>();
            int r = areaRadius.getInt();
            int cap = 0;
            for (long key : marked.keySet()) {
                ChunkPos c0 = new ChunkPos(key);
                for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                    ChunkPos ap = new ChunkPos(c0.x + dx, c0.z + dz);
                    long k = ap.toLong();
                    if ((dx == 0 && dz == 0) || marked.containsKey(k) || !drawn.add(k)) continue;
                    if (cap++ > 900) return;
                    box(b, ps, cam, ap.getMinBlockX(), y, ap.getMinBlockZ(), ap.getMinBlockX() + 16.0, y + 2,
                            ap.getMinBlockZ() + 16.0, ac, 0.8F);
                }
            }
        }
    }
}
