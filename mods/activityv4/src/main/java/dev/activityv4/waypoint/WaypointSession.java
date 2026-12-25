package dev.activityv4.waypoint;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.WorldSavePath;

public final class WaypointSession {
    private long lastLoadAttemptMillis;
    private ClientWorld loadedWorld;
    private String scope;
    private WaypointStore store;
    private String status;
    private MinecraftClient client = MinecraftClient.getInstance();

    public WaypointSession() {
    }

    public String dimension() {
        return this.client.world == null ? "minecraft:overworld" : this.client.world.getRegistryKey().getValue().toString();
    }

    public String status() {
        return this.status;
    }

    public WaypointStore store() {
        if (this.client.world == null || this.client.player == null) {
            return null;
        }
        String currentScope = this.scope();
        if (currentScope == null) {
            this.status = "Waiting for the server connection";
            return null;
        }
        if (currentScope.equals(this.scope) && this.store != null) {
            this.loadedWorld = this.client.world;
            return this.store;
        }
        if (currentScope.equals(this.scope) && this.store == null && System.currentTimeMillis() - this.lastLoadAttemptMillis < 2000L) {
            return null;
        }
        this.loadedWorld = this.client.world;
        this.lastLoadAttemptMillis = System.currentTimeMillis();
        this.scope = currentScope;
        this.store = null;
        try {
            this.store = new WaypointStore(WaypointStore.scopedFile(WaypointSession.config().resolve("waypoints"), this.scope));
            this.status = "";
        }
        catch (IOException loadError) {
            this.status = "Unable to read the saved waypoint file";
        }
        return this.store;
    }

    private String scope() {
        String serverScope;
        IntegratedServer integratedServer = this.client.getServer();
        if (integratedServer != null) {
            String savePath = String.valueOf(integratedServer.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize());
            return "save:" + savePath;
        }
        ServerInfo serverEntry = this.client.getCurrentServerEntry();
        if (serverEntry != null) {
            String address = serverEntry.address.toLowerCase(Locale.ROOT);
            return "server:" + address;
        }
        ClientPlayNetworkHandler networkHandler = this.client.getNetworkHandler();
        if (networkHandler == null) {
            serverScope = null;
        } else {
            String remoteAddress = String.valueOf(networkHandler.getConnection().getAddress());
            serverScope = "server:" + remoteAddress;
        }
        return serverScope;
    }

    static Path config() {
        return FabricLoader.getInstance().getConfigDir().resolve("activityv4");
    }

    public void connectionEnded() {
        this.lastLoadAttemptMillis = 0L;
        this.loadedWorld = null;
        this.scope = null;
        this.store = null;
        this.status = "Join a world to use waypoints";
    }
}
