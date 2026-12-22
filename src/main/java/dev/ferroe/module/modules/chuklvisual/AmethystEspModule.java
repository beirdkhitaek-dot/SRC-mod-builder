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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/** Amethyst ESP: finds unlit (never-touched) amethyst clusters below the surface; chunks with enough hits are marked. */
public class AmethystEspModule extends ChuklVisualModule {
    private static final int MIN_Y = -58;
    private static final int MAX_Y = 30;
    private static final int[][] NB = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    public final SliderSetting threshold = addSetting(new SliderSetting("Treshold", "Hits needed in one chunk before it is shown", 14, 1, 40, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Show Tracers", "Draw lines to the amethyst", true));
    public final BooleanSetting toast = addSetting(new BooleanSetting("Chat Alerts", "Tell me in chat when a new cluster chunk appears", true));
    public final ColorSetting color = addSetting(new ColorSetting("Color", "ESP color", 0xFFB464FF));

    private final Map<Long, Set<BlockPos>> found = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private final Map<Long, Long> lastScan = newScanMap();
    private int ticks;

    public AmethystEspModule() {
        super("Amethyst ESP", "Highlights chunks with lots of hidden amethyst (budding amethyst / clusters)");
    }

    @Override
    protected void onEnable() {
        found.clear();
        notified.clear();
        lastScan.clear();
    }

    @Override
    public void onTick() {
        if (++ticks % 2 != 0) return;
        var mc = mc();
        scan(lastScan, Math.min(mc.options.getEffectiveRenderDistance(), 10), 3000, this::scanChunk);
        if (mc.player != null) {
            int pcx = mc.player.blockPosition().getX() >> 4;
            int pcz = mc.player.blockPosition().getZ() >> 4;
            int r = mc.options.getEffectiveRenderDistance() + 1;
            found.keySet().removeIf(k -> {
                ChunkPos p = new ChunkPos(k);
                return Math.abs(p.x - pcx) > r || Math.abs(p.z - pcz) > r;
            });
        }
    }

    private static boolean amethyst(BlockState s) {
        return s.is(Blocks.BUDDING_AMETHYST) || s.is(Blocks.AMETHYST_CLUSTER);
    }

    private void scanChunk(ChunkPos cp, LevelChunk chunk) {
        var level = mc().level;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
        Set<BlockPos> hits = new HashSet<>();
        LevelChunkSection[] sections = chunk.getSections();
        int minY = chunk.getMinY();
        for (int si = 0; si < sections.length && hits.size() < 9000; si++) {
            int sy = minY + si * 16;
            if (sy > MAX_Y || sy + 16 < MIN_Y) continue;
            LevelChunkSection sec = sections[si];
            if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(AmethystEspModule::amethyst)) continue;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) for (int ly = 0; ly < 16; ly++) {
                int wy = sy + ly;
                if (wy < MIN_Y || wy > MAX_Y || !amethyst(sec.getBlockState(lx, ly, lz))) continue;
                pos.set(cp.getMinBlockX() + lx, wy, cp.getMinBlockZ() + lz);
                if (level.getBrightness(LightLayer.BLOCK, pos) != 0) continue;
                for (int[] d : NB) {
                    nb.set(pos.getX() + d[0], pos.getY() + d[1], pos.getZ() + d[2]);
                    if (level.getBrightness(LightLayer.BLOCK, nb) >= 4) {
                        hits.add(pos.immutable());
                        break;
                    }
                }
            }
        }
        long key = cp.toLong();
        if (hits.size() >= threshold.getInt()) {
            found.put(key, hits);
            if (toast.get() && notified.add(key)) {
                chat("Found " + hits.size() + " amethyst clusters at " + (cp.getMinBlockX() + 8) + " " + (cp.getMinBlockZ() + 8));
            }
        } else {
            found.remove(key);
            notified.remove(key);
        }
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        int fill = Colors.withAlpha(color.get(), 0.7F);
        int chunkC = Colors.withAlpha(color.get(), 0.8F);
        double maxD = Math.pow(mc().options.getEffectiveRenderDistance() * 16.0 + 16.0, 2);
        for (Map.Entry<Long, Set<BlockPos>> e : found.entrySet()) {
            ChunkPos cp = new ChunkPos(e.getKey());
            box(b, ps, cam, cp.getMinBlockX(), 55.0, cp.getMinBlockZ(), cp.getMinBlockX() + 16.0, 55.05,
                    cp.getMinBlockZ() + 16.0, chunkC, 1.4F);
            int boxes = 0;
            int lines = 0;
            for (BlockPos p : e.getValue()) {
                if (p.distToCenterSqr(cam.x, cam.y, cam.z) > maxD) continue;
                if (boxes++ < 400) block(b, ps, cam, p, fill);
                if (tracers.get() && lines++ < 80) tracerTo(b, ps, cam, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, fill);
                if (boxes >= 400 && (!tracers.get() || lines >= 80)) break;
            }
        }
    }
}
