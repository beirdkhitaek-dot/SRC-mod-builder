package dev.ferroe.module.modules.chuklvisual;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Growth evidence (stone touching amethyst, full beehives, long vines) - port of V3 AmethystLeakScan.growthSignal. */
final class GscFLeakScan {
    private GscFLeakScan() {}

    record GrowthSignal(int stone, int fullHives, int longVines) {
        static final GrowthSignal NONE = new GrowthSignal(0, 0, 0);

        boolean passes(int threshold, boolean hives) {
            return stone >= Math.max(1, threshold) || hives && fullHives >= 2 || longVines >= 3;
        }
    }

    static GrowthSignal growthSignal(Level world, LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        int bottomY = chunk.getMinY();
        ChunkPos pos = chunk.getPos();
        Set<Long> stone = new HashSet<>();
        BlockPos.MutableBlockPos nb = new BlockPos.MutableBlockPos();
        int hives = 0;
        int vines = 0;
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            int sectionY = bottomY + (i << 4);
            if (section == null || section.hasOnlyAir()) continue;
            boolean range = sectionY <= 64 && sectionY + 15 >= -64;
            if (!section.maybeHas(s -> range && isAmethystSignal(s) || isHive(s) || s.is(Blocks.VINE))) continue;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState state = section.getBlockState(lx, ly, lz);
                        if (range && isAmethystSignal(state)) {
                            int x = pos.getMinBlockX() + lx;
                            int y = sectionY + ly;
                            int z = pos.getMinBlockZ() + lz;
                            for (Direction d : Direction.values()) {
                                nb.set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
                                if (world.getBlockState(nb).is(Blocks.STONE)) stone.add(nb.asLong());
                            }
                        } else if (isHive(state) && state.getValue(BeehiveBlock.HONEY_LEVEL) >= 5) {
                            hives++;
                        } else if (state.is(Blocks.VINE)) {
                            nb.set(pos.getMinBlockX() + lx, sectionY + ly, pos.getMinBlockZ() + lz);
                            if (hangingVine(world, nb) > 5) vines++;
                        }
                    }
                }
            }
        }
        return stone.isEmpty() && hives == 0 && vines == 0 ? GrowthSignal.NONE : new GrowthSignal(stone.size(), hives, vines);
    }

    static int hangingVine(Level world, BlockPos tip) {
        if (world.getBlockState(tip.below()).is(Blocks.VINE)) return 0;
        int length = 0;
        BlockPos.MutableBlockPos at = tip.mutable();
        while (world.getBlockState(at).is(Blocks.VINE) && hangsFree(world, at)) {
            length++;
            at.move(Direction.UP);
        }
        return length;
    }

    private static boolean hangsFree(Level world, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState beside = world.getBlockState(pos.relative(side));
            if (!beside.isAir() && !beside.is(Blocks.VINE)) return false;
        }
        return true;
    }

    private static boolean isAmethystSignal(BlockState s) {
        return s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST) || s.is(Blocks.SMALL_AMETHYST_BUD)
                || s.is(Blocks.MEDIUM_AMETHYST_BUD) || s.is(Blocks.LARGE_AMETHYST_BUD) || s.is(Blocks.AMETHYST_CLUSTER);
    }

    private static boolean isHive(BlockState s) {
        return s.is(Blocks.BEEHIVE) || s.is(Blocks.BEE_NEST);
    }
}
