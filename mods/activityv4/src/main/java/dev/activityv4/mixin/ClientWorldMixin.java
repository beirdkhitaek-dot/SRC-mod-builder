package dev.activityv4.mixin;

import dev.activityv4.event.EventBus;
import dev.activityv4.event.WorldEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={ClientWorld.class})
public abstract class ClientWorldMixin {
    @Inject(method={"handleBlockUpdate(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V"}, at={@At(value="TAIL")})
    private void specterplus$blockUpdate(BlockPos blockPos, BlockState newState, int flags, CallbackInfo callbackInfo) {
        if (EventBus.hasListeners(WorldEvents.BlockUpdateEvent.class)) {
            BlockPos immutablePos = blockPos.toImmutable();
            EventBus.post(new WorldEvents.BlockUpdateEvent(immutablePos, ((ClientWorld)((Object)this)).getBlockState(immutablePos)));
        }
    }
}
