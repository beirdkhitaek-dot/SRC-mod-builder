package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.*;
import dev.ferroe.util.Colors;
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

/** Gooba Chunk Finder: scores chunks for likely bases (storage, workstations, builder blocks). */
public class ChunkFinderV1Module extends ChuklVisualModule {
    public final ModeSetting mode = addSetting(new ModeSetting("Mode", "Mode 1 = fast, Mode 3 = most thorough", "Mode 1", "Mode 1", "Mode 2", "Mode 3"));
    public final SliderSetting minScore = addSetting(new SliderSetting("Sensitivity", "Score a chunk needs. Lower finds more", 8, 2, 40, 1));
    public final BooleanSetting chat = addSetting(new BooleanSetting("Chat Alerts", "Tell me in chat when a chunk is found", true));
    public final ColorSetting color = addSetting(new ColorSetting("Color", "Highlight color", 0xFF50B4FF));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Draw a line to each found chunk", true));
    public final SliderSetting markerY = addSetting(new SliderSetting("Box Height Level", "Y level where the chunk box starts", 70, -64, 320, 1));
    public final SliderSetting boxHeight = addSetting(new SliderSetting("Box Size", "How tall the chunk box is", 12, 1, 64, 1));

    private final Map<Long, Integer> flagged = new ConcurrentHashMap<>();
    private final Set<Long> notified = ConcurrentHashMap.newKeySet();
    private final Map<Long, Long> lastScan = newScanMap();
    private int ticks;

    public ChunkFinderV1Module() {
        super("Chunk Finder v1", "Flags chunks that look like a base (chests, furnaces, beacons...)");
    }

    @Override
    protected void onEnable() {
        flagged.clear();
        notified.clear();
        lastScan.clear();
    }

    @Override
    public void onTick() {
        if (++ticks % 2 != 0) return;
        scan(lastScan, 5, 3000, (cp, chunk) -> {
            int s = score(cp, chunk);
            if (s >= minScore.getInt()) {
                Integer old = flagged.get(cp.toLong());
                if (old == null || s > old) {
                    flagged.put(cp.toLong(), s);
                    if (chat.get() && notified.add(cp.toLong())) {
                        chat("Base-like chunk at " + (cp.x * 16 + 8) + " " + (cp.z * 16 + 8) + " (score " + s + ")");
                    }
                }
            }
        });
    }

    private int score(ChunkPos cp, LevelChunk chunk) {
        int s = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int minY = Math.max(chunk.getMinY(), -64);
        int maxY = Math.min(chunk.getMaxY(), 160);
        boolean m2 = mode.is("Mode 2") || mode.is("Mode 3");
        boolean m3 = mode.is("Mode 3");
        int stepY = m3 ? 1 : 2;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = minY; y < maxY; y += stepY) {
            m.set(cp.getMinBlockX() + x, y, cp.getMinBlockZ() + z);
            Block b = chunk.getBlockState(m).getBlock();
            if (b == Blocks.AIR || b == Blocks.STONE || b == Blocks.DEEPSLATE) continue;
            if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL) s += 5;
            else if (b == Blocks.ENDER_CHEST) s += 8;
            else if (b == Blocks.HOPPER) s += 4;
            else if (b == Blocks.BEACON) s += 15;
            else if (b == Blocks.CRAFTING_TABLE) s += 3;
            else if (b == Blocks.FURNACE || b == Blocks.BLAST_FURNACE || b == Blocks.SMOKER) s += 3;
            else if (b == Blocks.ENCHANTING_TABLE) s += 6;
            else if (b == Blocks.ANVIL || b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL) s += 4;
            else if (b == Blocks.BREWING_STAND) s += 5;
            else if (b == Blocks.LECTERN) s += 3;
            else if (b == Blocks.LODESTONE) s += 7;
            else if (b == Blocks.RESPAWN_ANCHOR) s += 8;
            else if (b == Blocks.OBSIDIAN) s += 1;
            else if (b.getDescriptionId().contains("shulker_box")) s += 10;
            else if (m2 && (b == Blocks.COBBLESTONE || b == Blocks.COBBLED_DEEPSLATE)) s += 1;
            else if (m2 && (b == Blocks.SPONGE || b == Blocks.WET_SPONGE)) s += 4;
            else if (m2 && b == Blocks.TNT) s += 3;
            else if (m3 && (b == Blocks.PISTON || b == Blocks.STICKY_PISTON)) s += 3;
            else if (m3 && (b == Blocks.REDSTONE_BLOCK || b == Blocks.REDSTONE_WIRE)) s += 1;
            else if (m3 && (b == Blocks.DISPENSER || b == Blocks.DROPPER)) s += 3;
        }
        return s;
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        int c = Colors.withAlpha(color.get(), 0.9F);
        double y = markerY.get();
        double h = boxHeight.get();
        for (long key : flagged.keySet()) {
            ChunkPos cp = new ChunkPos(key);
            chunkBox(b, ps, cam, cp, y, h, c);
            if (tracers.get()) tracerTo(b, ps, cam, cp.getMinBlockX() + 8, y + h / 2.0, cp.getMinBlockZ() + 8, c);
        }
    }
}
