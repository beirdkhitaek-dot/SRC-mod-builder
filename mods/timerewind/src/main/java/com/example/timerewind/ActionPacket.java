package com.example.timerewind;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: "the player pressed a key". */
public class ActionPacket {
    public enum Action { QUICKSAVE, QUICKLOAD, REWIND_START, REWIND_STOP }

    private final Action action;

    public ActionPacket(Action action) {
        this.action = action;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(action);
    }

    public static ActionPacket decode(FriendlyByteBuf buf) {
        return new ActionPacket(buf.readEnum(Action.class));
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) return;
            switch (action) {
                case QUICKSAVE -> SnapshotManager.quicksave(player);
                case QUICKLOAD -> SnapshotManager.quickload(player);
                case REWIND_START -> SnapshotManager.setRewinding(player, true);
                case REWIND_STOP -> SnapshotManager.setRewinding(player, false);
            }
        });
        c.setPacketHandled(true);
    }
}
