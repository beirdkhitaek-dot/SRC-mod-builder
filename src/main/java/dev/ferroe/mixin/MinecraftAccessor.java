package dev.ferroe.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({Minecraft.class})
public interface MinecraftAccessor {
   @Accessor("rightClickDelay")
   int FerroeClient$getRightClickDelay();

   @Accessor("rightClickDelay")
   void FerroeClient$setRightClickDelay(int var1);

   @Invoker("startAttack")
   boolean FerroeClient$startAttack();

   @Invoker("startUseItem")
   void FerroeClient$startUseItem();
}
