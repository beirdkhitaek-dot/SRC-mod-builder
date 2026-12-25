package dev.activityv4.util;

public final class PackedChunkPos {
    private PackedChunkPos() {
    }

    public static long pack(int chunkX, int chunkZ) {
        return (long)chunkX & 0xFFFFFFFFL | (long)chunkZ << 32;
    }

    public static int unpackX(long packedKey) {
        return (int)packedKey;
    }

    public static int unpackZ(long packedKey) {
        return (int)(packedKey >> 32);
    }
}
