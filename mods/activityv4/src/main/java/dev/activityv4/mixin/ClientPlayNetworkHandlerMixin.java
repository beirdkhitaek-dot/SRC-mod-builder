package dev.activityv4.mixin;

import dev.activityv4.event.EventBus;
import dev.activityv4.event.InventoryEvents;
import dev.activityv4.event.WorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={ClientPlayNetworkHandler.class})
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method={"onChunkData(Lnet/minecraft/network/packet/s2c/play/ChunkDataS2CPacket;)V"}, at={@At(value="TAIL")})
    private void specterplus$chunkData(ChunkDataS2CPacket packet, CallbackInfo callbackInfo) {
        WorldChunk chunk;
        ClientWorld world;
        if (EventBus.hasListeners(WorldEvents.ChunkLoadEvent.class) && (world = MinecraftClient.getInstance().world) != null && (chunk = world.getChunkManager().getChunk(packet.getChunkX(), packet.getChunkZ(), ChunkStatus.FULL, false)) != null) {
            EventBus.post(new WorldEvents.ChunkLoadEvent(chunk));
        }
    }

    @Inject(method={"onScreenHandlerSlotUpdate(Lnet/minecraft/network/packet/s2c/play/ScreenHandlerSlotUpdateS2CPacket;)V"}, at={@At(value="TAIL")})
    private void specterplus$slotUpdate(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo callbackInfo) {
        if (packet.getSyncId() == 0 && EventBus.hasListeners(InventoryEvents.SlotUpdateEvent.class)) {
            EventBus.post(new InventoryEvents.SlotUpdateEvent(packet.getSlot()));
        }
    }

    @Inject(method={"onInventory(Lnet/minecraft/network/packet/s2c/play/InventoryS2CPacket;)V"}, at={@At(value="TAIL")})
    private void specterplus$inventory(InventoryS2CPacket packet, CallbackInfo callbackInfo) {
        if (packet.syncId() == 0 && EventBus.hasListeners(InventoryEvents.InventorySyncEvent.class)) {
            EventBus.post(InventoryEvents.InventorySyncEvent.INSTANCE);
        }
    }
}
