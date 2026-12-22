package dev.ferroe.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tracks pistons the server just moved.
 * <p>
 * A static piston is furniture and highlighting it permanently is noise — what
 * actually matters is a piston <em>firing</em>, because that means a farm or a
 * door is running right now. Every server block change on a piston starts a
 * short flash, so an extend lights it up, the retract lights it up again, and
 * the rest of the time it stays invisible.
 */
public final class PistonFlashTracker {
    /** How long one extend or retract stays lit. */
    private static final long FLASH_NANOS = 700_000_000L;
    /** Bound the map so a redstone farm cannot grow it without limit. */
    private static final int MAX_TRACKED = 512;

    private static final Map<Long, Long> firedAt = new ConcurrentHashMap<>();

    private PistonFlashTracker() {
    }

    public static void clear() {
        firedAt.clear();
    }

    /** Called for every server-driven block change. */
    public static void onBlockChange(BlockPos pos, BlockState state) {
        if (!isPiston(state)) {
            return;
        }
        if (firedAt.size() >= MAX_TRACKED) {
            prune();
        }
        firedAt.put(pos.asLong(), System.nanoTime());
    }

    private static boolean isPiston(BlockState state) {
        if (state == null) {
            return false;
        }
        return state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON)
                || state.is(Blocks.MOVING_PISTON) || state.is(Blocks.PISTON_HEAD);
    }

    /**
     * Flash strength for a piston, 0 when it is idle. Ramps up fast and fades
     * out so a burst of movement reads as a pulse rather than a steady glow.
     */
    public static float flash(int x, int y, int z) {
        Long fired = firedAt.get(BlockPos.asLong(x, y, z));
        if (fired == null) {
            return 0.0F;
        }
        long age = System.nanoTime() - fired;
        if (age < 0L || age >= FLASH_NANOS) {
            firedAt.remove(BlockPos.asLong(x, y, z));
            return 0.0F;
        }
        float t = (float) age / (float) FLASH_NANOS;
        // Quick attack, long decay.
        return t < 0.15F ? t / 0.15F : 1.0F - (t - 0.15F) / 0.85F;
    }

    /** Calls the consumer for every piston that is still flashing. */
    public static void forEachActive(java.util.function.LongConsumer consumer) {
        for (Long key : firedAt.keySet()) {
            consumer.accept(key);
        }
    }

    private static void prune() {
        long now = System.nanoTime();
        firedAt.entrySet().removeIf(entry -> now - entry.getValue() >= FLASH_NANOS);
    }
}
