package dev.activityv4.debug;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.math.BlockPos;

final class LocalBreaks {
    private static final long IGNORE_MS = 3000L;
    private static final int COLUMN_REACH = 32;
    private static final ConcurrentHashMap<Long, Long> recent = new ConcurrentHashMap();
    private static int sentCount;

    private LocalBreaks() {
    }

    static void sent(Object rawPacket) {
        Packet packet = (Packet)rawPacket;
        if (!(packet instanceof PlayerActionC2SPacket)) {
            return;
        }
        PlayerActionC2SPacket actionPacket = (PlayerActionC2SPacket)packet;
        PlayerActionC2SPacket.Action action = actionPacket.getAction();
        if (action != PlayerActionC2SPacket.Action.START_DESTROY_BLOCK && action != PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK) {
            return;
        }
        long now = System.currentTimeMillis();
        recent.put(actionPacket.getPos().asLong(), now + 3000L);
        if ((++sentCount & 0x3F) == 0) {
            recent.values().removeIf(expiresAt -> expiresAt < now);
        }
    }

    static boolean ignore(BlockPos pos) {
        int blockY;
        long now = System.currentTimeMillis();
        for (int depth = 0; depth <= 32 && (blockY = pos.getY() - depth) >= -2048; ++depth) {
            Long expiry = recent.get(BlockPos.asLong(pos.getX(), blockY, pos.getZ()));
            if (expiry == null || expiry < now) continue;
            return true;
        }
        return false;
    }
}
