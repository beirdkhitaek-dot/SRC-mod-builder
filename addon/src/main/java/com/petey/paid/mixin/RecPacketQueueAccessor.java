package com.petey.paid.mixin;


import net.minecraft.network.PacketApplyBatcher;
import org.spongepowered.asm.mixin.Mixin;
import java.util.Queue;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PacketApplyBatcher.class)
public interface RecPacketQueueAccessor {
   @Accessor("entries")
   Queue<?> getEntries();
}
