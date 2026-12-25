package dev.activityv4.debug;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.math.BlockPos;

final class KelpEvidence {
    private static final long SAMPLE_LIFETIME_MS = 30000L;
    private static final int NEARBY_DISTANCE = 8;
    private static final int MAX_SAMPLES = 4096;
    private static final Map<Long, Sample> samples = new HashMap<Long, Sample>();

    private KelpEvidence() {
    }

    static synchronized boolean confirm(BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        long now = System.currentTimeMillis();
        samples.values().removeIf(sample -> now - sample.time > 30000L);
        boolean confirmed = false;
        for (Sample earlierSample : samples.values()) {
            int distance = Math.abs(x - earlierSample.x) + Math.abs(z - earlierSample.z);
            if (distance <= 0 || distance > 8) continue;
            confirmed = true;
            break;
        }
        if (samples.size() > 4096) {
            samples.clear();
        }
        long column = (long)x << 32 | (long)z & 0xFFFFFFFFL;
        samples.put(column, new Sample(x, z, now));
        return confirmed;
    }

    private record Sample(int x, int z, long time) {
    }
}
