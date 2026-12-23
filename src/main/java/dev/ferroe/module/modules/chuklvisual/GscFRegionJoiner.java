package dev.ferroe.module.modules.chuklvisual;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;

/** Joins nearby flagged chunks into one connected area (port of V3 ChunkRegionJoiner). */
final class GscFRegionJoiner {
    private GscFRegionJoiner() {}

    static Set<ChunkPos> build(List<ChunkPos> chunks, int radius) {
        Set<ChunkPos> out = new HashSet<>();
        int n = chunks.size();
        int reach = Math.max(2, radius * 2);
        int bucket = reach + 1;
        boolean[] seen = new boolean[n];
        Map<Long, List<Integer>> buckets = new HashMap<>();
        for (int i = 0; i < n; i++) {
            ChunkPos c = chunks.get(i);
            buckets.computeIfAbsent(ChunkPos.asLong(Math.floorDiv(c.x, bucket), Math.floorDiv(c.z, bucket)),
                    k -> new ArrayList<>()).add(i);
        }
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            if (seen[i]) continue;
            List<ChunkPos> group = new ArrayList<>();
            queue.add(i);
            seen[i] = true;
            while (!queue.isEmpty()) {
                int cur = queue.poll();
                ChunkPos c = chunks.get(cur);
                group.add(c);
                int bx = Math.floorDiv(c.x, bucket);
                int bz = Math.floorDiv(c.z, bucket);
                List<Integer> next = new ArrayList<>();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        List<Integer> members = buckets.get(ChunkPos.asLong(bx + dx, bz + dz));
                        if (members == null) continue;
                        for (int j : members) {
                            ChunkPos o = chunks.get(j);
                            if (!seen[j] && Math.max(Math.abs(c.x - o.x), Math.abs(c.z - o.z)) <= reach) next.add(j);
                        }
                    }
                }
                next.sort(null);
                for (int j : next) {
                    seen[j] = true;
                    queue.add(j);
                }
            }
            connect(out, group);
        }
        return out;
    }

    private static void connect(Set<ChunkPos> out, List<ChunkPos> group) {
        Set<ChunkPos> joined = new HashSet<>(group);
        int n = group.size();
        if (n < 2) {
            out.addAll(joined);
            return;
        }
        int[] best = new int[n];
        int[] from = new int[n];
        boolean[] done = new boolean[n];
        Arrays.fill(best, Integer.MAX_VALUE);
        Arrays.fill(from, -1);
        done[0] = true;
        int last = 0;
        for (int step = 1; step < n; step++) {
            int pick = -1;
            for (int j = 0; j < n; j++) {
                if (done[j]) continue;
                int dx = group.get(last).x - group.get(j).x;
                int dz = group.get(last).z - group.get(j).z;
                int d = dx * dx + dz * dz;
                if (d < best[j] || d == best[j] && (from[j] < 0 || last < from[j])) {
                    best[j] = d;
                    from[j] = last;
                }
                if (pick < 0 || best[j] < best[pick]
                        || best[j] == best[pick] && (from[j] < from[pick] || from[j] == from[pick] && j < pick)) {
                    pick = j;
                }
            }
            if (pick < 0) break;
            ChunkPos a = group.get(from[pick]);
            ChunkPos b = group.get(pick);
            rectangle(joined, Math.min(a.x, b.x), Math.min(a.z, b.z), Math.max(a.x, b.x), Math.max(a.z, b.z));
            done[pick] = true;
            last = pick;
        }
        out.addAll(joined);
        for (ChunkPos c : joined) rectangle(out, c.x - 1, c.z - 1, c.x + 1, c.z + 1);
    }

    private static void rectangle(Set<ChunkPos> out, int minX, int minZ, int maxX, int maxZ) {
        for (int x = minX; x <= maxX; x++)
            for (int z = minZ; z <= maxZ; z++) out.add(new ChunkPos(x, z));
    }
}
