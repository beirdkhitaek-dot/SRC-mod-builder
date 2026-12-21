package dev.gooba.addon.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Spreads chunk scans over many ticks so the game never freezes: nearest chunks first, each chunk is only
 * rescanned after a while, and a tick stops scanning once its time budget is used up.
 */
public final class ScanBudget {
    /** Most milliseconds one module may spend scanning in a single tick. */
    public static volatile double budgetMs = 3.0;

    private static final Map<String, Long> TICK_NANOS = new HashMap<>();

    private ScanBudget() {}

    /** Scans chunks around the player. Returns how many chunks were scanned this call. */
    public static int run(String name, Map<Long, Long> lastScan, int radius, long rescanMs, BiConsumer<ChunkPos, WorldChunk> scan) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return 0;
        ChunkPos c = mc.player.getChunkPos();
        long now = System.currentTimeMillis();
        long start = System.nanoTime();
        long budget = (long) (budgetMs * 1_000_000L);
        int scanned = 0;

        outer:
        for (int r = 0; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    ChunkPos cp = new ChunkPos(c.x + dx, c.z + dz);
                    long key = cp.toLong();
                    Long t = lastScan.get(key);
                    if (t != null && now - t < rescanMs) continue;
                    if (!mc.world.getChunkManager().isChunkLoaded(cp.x, cp.z)) continue;
                    WorldChunk chunk = mc.world.getChunk(cp.x, cp.z);
                    if (chunk == null || chunk.isEmpty()) continue;
                    if (scanned > 0 && System.nanoTime() - start > budget) break outer; // keep going next tick
                    scan.accept(cp, chunk);
                    lastScan.put(key, now);
                    scanned++;
                }
            }
        }
        long used = System.nanoTime() - start;
        synchronized (TICK_NANOS) { TICK_NANOS.merge(name, used, Long::sum); }
        lastScan.keySet().removeIf(k -> {
            ChunkPos p = new ChunkPos(k);
            return Math.abs(p.x - c.x) > radius + 2 || Math.abs(p.z - c.z) > radius + 2;
        });
        return scanned;
    }

    /** Debug helper: takes and clears the scanning time used since the last call, per module. */
    public static Map<String, Long> takeTimes() {
        synchronized (TICK_NANOS) {
            Map<String, Long> copy = new HashMap<>(TICK_NANOS);
            TICK_NANOS.clear();
            return copy;
        }
    }
}
