package dev.ferroe.mixin;

import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({AbstractContainerScreen.class})
public interface AbstractContainerScreenAccessor {
   @Accessor("hoveredSlot")
   Slot getHoveredSlot();

   @Accessor("leftPos")
   int getLeftPos();

   @Accessor("topPos")
   int getTopPos();

   @Accessor("imageWidth")
   int getImageWidth();

   @Accessor("imageHeight")
   int getImageHeight();
}
