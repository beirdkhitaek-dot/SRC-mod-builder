package dev.ferroe.render;

import net.minecraft.world.level.ChunkPos;

/**
 * Snaps 16×16 chunk flags onto a fixed 2×2 chunk (32×32 block) macro grid for rendering.
 */
public final class MacroChunkOverlay {

    public static final int MACRO_CHUNK_SPAN = 2;
    public static final int MACRO_BLOCK_SIZE = MACRO_CHUNK_SPAN * 16;

    private MacroChunkOverlay() {
    }

    public static long macroKey(long chunkKey) {
        int cx = Math.floorDiv(ChunkPos.getX(chunkKey), MACRO_CHUNK_SPAN) * MACRO_CHUNK_SPAN;
        int cz = Math.floorDiv(ChunkPos.getZ(chunkKey), MACRO_CHUNK_SPAN) * MACRO_CHUNK_SPAN;
        return ChunkPos.asLong(cx, cz);
    }

    public static long macroKey(ChunkPos pos) {
        return macroKey(pos.toLong());
    }

    public static ChunkPos macroChunkPos(long chunkKey) {
        return new ChunkPos(ChunkPos.getX(macroKey(chunkKey)), ChunkPos.getZ(macroKey(chunkKey)));
    }

    public static double minX(long macroKey) {
        return ChunkPos.getX(macroKey) << 4;
    }

    public static double minZ(long macroKey) {
        return ChunkPos.getZ(macroKey) << 4;
    }

    public static double maxX(long macroKey) {
        return minX(macroKey) + MACRO_BLOCK_SIZE;
    }

    public static double maxZ(long macroKey) {
        return minZ(macroKey) + MACRO_BLOCK_SIZE;
    }
}
