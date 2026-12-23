package dev.ferroe.module.modules.chuklvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.settings.*;
import dev.ferroe.util.Colors;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * Gooba Chunk Finder v1: a port of Gooba-Build-V3's
 * {@code ru.avdeeeeeva.module.impl.donut.ChunkFinder} (Yarn mappings) to Mojang mappings and
 * Ferroe's module system. Same detection rule as the original: a vein of diorite/andesite/gravel/
 * sand with nothing above it and solid stone/deepslate... wait, stone on all four sides for its
 * whole depth is an "enclosed" vein, i.e. a hand-dug staircase or tunnel someone covered back up.
 * Sand only counts outside desert biomes. Runs as a budgeted per-tick scan rather than the
 * original's incremental cursor, which keeps it light enough for low-end/Android devices.
 */
public class ChunkFinderV1Module extends ChuklVisualModule {
    private static final int MIN_VEIN_LENGTH_DEFAULT = 3;

    public final ModeSetting mode = addSetting(new ModeSetting("Mode", "Mode 1 = fast (vein 3), Mode 2 = vein 4, Mode 3 = most thorough (vein 5)", "Mode 1", "Mode 1", "Mode 2", "Mode 3"));
    public final BooleanSetting chatNotify = addSetting(new BooleanSetting("Chat Notification", "Tell me in chat when a chunk is found", true));
    public final BooleanSetting sound = addSetting(new BooleanSetting("Sound", "Play a sound when a chunk is found", true));
    public final ColorSetting color = addSetting(new ColorSetting("Chunk Color", "Highlight color", 0xC8A0D429));
    public final SliderSetting chunkAlpha = addSetting(new SliderSetting("Chunk Alpha", "Opacity of the highlight", 200, 0, 255, 1));
    public final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Draw a line to each found chunk", true));
    public final SliderSetting tracersAlpha = addSetting(new SliderSetting("Tracers Alpha", "Opacity of the tracer line", 255, 0, 255, 1));

    private final Map<Long, BlockPos> flagged = new ConcurrentHashMap<>();
    private final Map<Long, Long> lastScan = newScanMap();
    private int ticks;

    public ChunkFinderV1Module() {
        super("Chunk Finder v1", "Scans for chunks with a hand-dug, covered-up vein (Gooba-Build-V3 port)");
        tracersAlpha.visibleWhen(this::tracersOn);
    }

    private boolean tracersOn() {
        return tracers.get();
    }

    @Override
    protected void onEnable() {
        flagged.clear();
        lastScan.clear();
    }

    @Override
    public void onTick() {
        var mc = mc();
        if (mc.level == null || mc.player == null) return;
        if (++ticks % 2 != 0) return;

        if (ticks % 40 == 0) {
            flagged.keySet().removeIf(key -> {
                ChunkPos cp = new ChunkPos(key);
                return mc.level.getChunkSource().getChunkNow(cp.x, cp.z) == null;
            });
        }

        int veinLength = switch (mode.get()) {
            case "Mode 2" -> 4;
            case "Mode 3" -> 5;
            default -> MIN_VEIN_LENGTH_DEFAULT;
        };

        scan(lastScan, 5, 3000, (cp, chunk) -> {
            long key = cp.toLong();
            if (flagged.containsKey(key)) return;
            BlockPos dig = findEnclosedVein(chunk, veinLength);
            if (dig != null) {
                flagged.put(key, dig);
                notifyFlag(dig);
            }
        });
    }

    private BlockPos findEnclosedVein(LevelChunk chunk, int veinLength) {
        var level = mc().level;
        ChunkPos cp = chunk.getPos();
        int minY = Math.max(chunk.getMinY(), -60);
        int maxY = Math.min(chunk.getMaxY() - 1, 40);
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

        for (int lx = 1; lx < 15; lx++) {
            for (int lz = 1; lz < 15; lz++) {
                for (int y = maxY; y >= minY; y--) {
                    int x = cp.getMinBlockX() + lx;
                    int z = cp.getMinBlockZ() + lz;
                    probe.set(x, y, z);
                    Block block = chunk.getBlockState(probe).getBlock();
                    if (!isTarget(block)) continue;
                    if (block == Blocks.SAND && y >= 50) continue;

                    if (enclosed(chunk, probe, x, y, z, block, veinLength)) {
                        if (block == Blocks.SAND) {
                            Biome biome = level.getBiome(probe).value();
                            if (level.getBiomeManager() != null && biomeIsDesert(level, probe)) continue;
                        }
                        return new BlockPos(x, y, z);
                    }
                }
            }
        }
        return null;
    }

    private boolean biomeIsDesert(net.minecraft.client.multiplayer.ClientLevel level, BlockPos pos) {
        return level.getBiome(pos).is(BiomeTags.HAS_DESERT_PYRAMID) || level.getBiome(pos).is(net.minecraft.world.level.biome.Biomes.DESERT);
    }

    private static boolean isTarget(Block b) {
        return b == Blocks.DIORITE || b == Blocks.ANDESITE || b == Blocks.GRAVEL || b == Blocks.SAND;
    }

    /** Above is not the target block, and the column below is solid target for veinLength, boxed in stone on all 4 sides. */
    private boolean enclosed(LevelChunk chunk, BlockPos.MutableBlockPos probe, int x, int y, int z, Block target, int required) {
        var level = mc().level;
        if (blockAt(level, chunk, probe, x, y + 1, z) == target) return false;
        for (int depth = 1; depth < required; depth++) {
            if (blockAt(level, chunk, probe, x, y - depth, z) != target) return false;
        }
        int length = required;
        while (length <= 21 && blockAt(level, chunk, probe, x, y - length, z) == target) length++;
        for (int depth = 0; depth < length; depth++) {
            int yy = y - depth;
            if (blockAt(level, chunk, probe, x - 1, yy, z) != Blocks.STONE
                    || blockAt(level, chunk, probe, x + 1, yy, z) != Blocks.STONE
                    || blockAt(level, chunk, probe, x, yy, z - 1) != Blocks.STONE
                    || blockAt(level, chunk, probe, x, yy, z + 1) != Blocks.STONE) {
                return false;
            }
        }
        return true;
    }

    private Block blockAt(net.minecraft.client.multiplayer.ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos probe, int x, int y, int z) {
        probe.set(x, y, z);
        if (y < chunk.getMinY() || y >= chunk.getMaxY()) return Blocks.AIR;
        if ((x >> 4) == chunk.getPos().x && (z >> 4) == chunk.getPos().z) {
            return chunk.getBlockState(probe).getBlock();
        }
        if (level == null || !level.hasChunk(x >> 4, z >> 4)) return Blocks.AIR;
        return level.getBlockState(probe).getBlock();
    }

    private void notifyFlag(BlockPos dig) {
        var mc = mc();
        if (mc.player == null) return;
        if (chatNotify.get()) {
            chat("Chunk Found at " + dig.getX() + ", " + dig.getY() + ", " + dig.getZ());
        }
        if (sound.get()) {
            mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2F, 1.2F);
        }
    }

    @Override
    public void renderWorld(MultiBufferSource.BufferSource b, PoseStack ps, Vec3 cam) {
        if (flagged.isEmpty()) return;
        int fillColor = Colors.withAlpha(color.get(), chunkAlpha.getInt() / 255.0F);
        for (var entry : flagged.entrySet()) {
            ChunkPos cp = new ChunkPos(entry.getKey());
            BlockPos dig = entry.getValue();
            chunkBox(b, ps, cam, cp, 60.0, 0.05, fillColor);
            if (tracers.get()) {
                int tColor = Colors.withAlpha(color.get(), tracersAlpha.getInt() / 255.0F);
                tracerTo(b, ps, cam, dig.getX() + 0.5, dig.getY() + 0.5, dig.getZ() + 0.5, tColor);
            }
        }
    }
}
