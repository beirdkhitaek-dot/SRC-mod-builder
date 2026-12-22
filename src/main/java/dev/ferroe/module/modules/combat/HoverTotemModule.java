package dev.ferroe.module.modules.combat;

import dev.ferroe.mixin.AbstractContainerScreenAccessor;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;

public class HoverTotemModule extends Module {
   public final SliderSetting tickDelay = addSetting(new SliderSetting("Tick Delay", "Ticks between hover swaps", 0.0, 0.0, 20.0, 1.0));
   public final BooleanSetting hotbarTotem = addSetting(new BooleanSetting("Hotbar Totem", "Also move hovered totem into configured hotbar slot", true));
   public final SliderSetting hotbarSlot = addSetting(new SliderSetting("Hotbar Slot", "Hotbar slot for totem", 1.0, 1.0, 9.0, 1.0));
   public final BooleanSetting autoSwitchToTotem = addSetting(new BooleanSetting("Auto Switch To Totem", "Select hotbar slot when it already holds a totem", false));
   private int tickCounter;

   public HoverTotemModule() {
      super("Hover Totem", "Equip totem when hovering over one in inventory", Category.COMBAT);
   }

   @Override
   protected void onEnable() {
      tickCounter = 0;
   }

   @Override
   protected void onDisable() {
      tickCounter = 0;
   }

   @Override
   public void onTick() {
      Minecraft client = Minecraft.getInstance();
      if (client.player == null || client.gameMode == null || !InventoryHelper.allowTotemAutomation(client)) {
         return;
      }

      if (autoSwitchToTotem.get() && hotbarTotem.get()) {
         int slot = hotbarSlot.getInt() - 1;
         if (client.player.getInventory().getItem(slot).is(Items.TOTEM_OF_UNDYING)) {
            InventoryHelper.swap(slot);
         }
      }

      if (!(client.screen instanceof AbstractContainerScreen<?> handledScreen)) {
         tickCounter = 0;
         return;
      }

      ++tickCounter;
      if (tickCounter < tickDelay.getInt()) {
         return;
      }
      tickCounter = 0;

      Slot focusedSlot = getFocusedSlot(handledScreen);
      if (focusedSlot == null || !focusedSlot.hasItem() || !focusedSlot.getItem().is(Items.TOTEM_OF_UNDYING)) {
         return;
      }

      int syncId = handledScreen.getMenu().containerId;
      int slotId = focusedSlot.index;

      if (!client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
         performOffhandSwap(client, syncId, slotId);
         return;
      }

      if (hotbarTotem.get()) {
         int hotbarIndex = hotbarSlot.getInt() - 1;
         if (!client.player.getInventory().getItem(hotbarIndex).is(Items.TOTEM_OF_UNDYING)) {
            client.gameMode.handleInventoryMouseClick(syncId, slotId, hotbarIndex, ClickType.SWAP, client.player);
         }
      }
   }

   /**
    * One atomic SWAP to the offhand instead of the three-click pickup shuffle.
    * Fewer packets, and it can never strand the totem on the cursor if the
    * sequence is interrupted midway.
    */
   private static void performOffhandSwap(Minecraft client, int syncId, int slotId) {
      client.gameMode.handleInventoryMouseClick(
            syncId, slotId, InventoryHelper.OFFHAND_SWAP_BUTTON, ClickType.SWAP, client.player);
   }

   private Slot getFocusedSlot(AbstractContainerScreen<?> screen) {
      return ((AbstractContainerScreenAccessor) screen).getHoveredSlot();
   }
}
