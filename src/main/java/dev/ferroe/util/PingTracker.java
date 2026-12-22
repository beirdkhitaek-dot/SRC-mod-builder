package dev.ferroe.util;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;

/** Client-side RTT via ping request/pong — tab-list latency is often 0 for self. */
public final class PingTracker {
    private static int ping;
    private static long pendingAtMs;
    private static int tickCounter;

    private PingTracker() {
    }

    public static void tick(ClientPacketListener listener) {
        if (listener.getLevel() == null) {
            return;
        }
        Connection conn = listener.getConnection();
        if (conn == null || !conn.isConnected()) {
            return;
        }
        if (++tickCounter % 20 != 0) {
            return;
        }
        long now = System.currentTimeMillis();
        pendingAtMs = now;
        conn.send(new ServerboundPingRequestPacket(now));
    }

    public static void onPongResponse(ClientboundPongResponsePacket packet) {
        if (pendingAtMs <= 0L) {
            return;
        }
        long sent = packet.time();
        if (sent != pendingAtMs) {
            return;
        }
        int sample = (int) Math.max(0L, System.currentTimeMillis() - sent);
        ping = ping <= 0 ? sample : (int) (ping * 0.7F + sample * 0.3F);
        pendingAtMs = 0L;
    }

    public static int get() {
        return ping;
    }

    public static void reset() {
        ping = 0;
        pendingAtMs = 0L;
        tickCounter = 0;
    }
}
