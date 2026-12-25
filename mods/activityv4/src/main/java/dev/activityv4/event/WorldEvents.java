package dev.activityv4.event;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

public final class WorldEvents {
    private WorldEvents() {
    }

    public static final class ChunkLoadEvent {
        public final WorldChunk chunk;

        public ChunkLoadEvent(WorldChunk chunk) {
            this.chunk = chunk;
        }
    }

    public static final class BlockUpdateEvent {
        public final BlockPos blockPos;
        public final BlockState blockState;

        public BlockUpdateEvent(BlockPos pos, BlockState state) {
            this.blockPos = pos;
            this.blockState = state;
        }
    }
}
