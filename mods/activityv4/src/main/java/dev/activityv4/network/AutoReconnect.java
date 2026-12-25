package dev.activityv4.network;

import dev.activityv4.event.ConnectionEvents;
import dev.activityv4.event.EventBus;
import dev.activityv4.event.PacketEvent;
import dev.activityv4.event.TickEvents;
import dev.activityv4.util.ActivityLog;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.login.LoginDisconnectS2CPacket;
import net.minecraft.text.Text;

public final class AutoReconnect {
    private static final long RECONNECT_DELAY_MS = 4000L;
    private static final long RECONNECT_JITTER_MS = 2500L;
    private static final long BAN_MEMORY_MS = 15000L;
    private static final String[] BAN_KEYWORDS = new String[]{"banned", "ban ", "blacklist", "suspended"};
    private static final Random RANDOM = new Random();
    private static boolean listenersRegistered;
    private static volatile boolean enabled;
    private static ServerInfo lastServer;
    private static long reconnectAt;
    private static volatile long bannedAt;

    private AutoReconnect() {
    }

    public static void registerListeners() {
        if (!listenersRegistered) {
            listenersRegistered = true;
            EventBus.subscribe(AutoReconnect.class, ConnectionEvents.JoinEvent.class, joinEvent -> {
                MinecraftClient client = MinecraftClient.getInstance();
                ServerInfo serverEntry = client.getCurrentServerEntry();
                if (serverEntry != null) {
                    lastServer = serverEntry;
                }
                bannedAt = 0L;
                reconnectAt = 0L;
            });
            EventBus.subscribe(AutoReconnect.class, PacketEvent.PacketReceiveEvent.class, packetEvent -> {
                Packet packet = packetEvent.packet;
                if (packet instanceof DisconnectS2CPacket) {
                    DisconnectS2CPacket disconnectPacket = (DisconnectS2CPacket)packet;
                    AutoReconnect.checkDisconnectReason(disconnectPacket.reason());
                } else {
                    Packet otherPacket = packetEvent.packet;
                    if (otherPacket instanceof LoginDisconnectS2CPacket) {
                        LoginDisconnectS2CPacket loginDisconnectPacket = (LoginDisconnectS2CPacket)otherPacket;
                        AutoReconnect.checkDisconnectReason(loginDisconnectPacket.reason());
                    }
                }
            });
            EventBus.subscribe(AutoReconnect.class, TickEvents.EndTickEvent.class, tickEvent -> AutoReconnect.handleReconnect());
        }
    }

    public static void setEnabled(boolean shouldReconnect) {
        enabled = shouldReconnect;
        reconnectAt = 0L;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static String getBlockReason() {
        return bannedAt != 0L && System.currentTimeMillis() - bannedAt < 15000L ? "you were banned" : null;
    }

    public static boolean isBanMessage(String message) {
        if (message == null) {
            return false;
        }
        String lowercased = message.toLowerCase(Locale.ROOT);
        for (String keyword : BAN_KEYWORDS) {
            if (!lowercased.contains(keyword)) continue;
            return true;
        }
        return false;
    }

    private static void checkDisconnectReason(Text reason) {
        if (reason != null && AutoReconnect.isBanMessage(reason.getString())) {
            bannedAt = System.currentTimeMillis();
        }
    }

    private static void handleReconnect() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || lastServer == null || !(client.currentScreen instanceof DisconnectedScreen)) {
            reconnectAt = 0L;
        } else if (AutoReconnect.getBlockReason() != null) {
            ActivityLog.LOGGER.info("Not reconnecting: {}", (Object)AutoReconnect.getBlockReason());
            enabled = false;
        } else {
            long now = System.currentTimeMillis();
            if (reconnectAt == 0L) {
                reconnectAt = now + 4000L + (long)(RANDOM.nextDouble() * 2500.0);
            } else if (now >= reconnectAt) {
                reconnectAt = 0L;
                ActivityLog.LOGGER.info("Reconnecting to {}", (Object)AutoReconnect.lastServer.address);
                ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), client, ServerAddress.parse(AutoReconnect.lastServer.address), lastServer, false, null);
            }
        }
    }
}
