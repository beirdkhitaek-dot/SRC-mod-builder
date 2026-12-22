package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.InventoryHelper;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

public class AutoInventoryTotemModule extends Module {
   public final SliderSetting delay = (SliderSetting)this.addSetting(new SliderSetting("Delay", "Ticks between totem moves while inventory is open", (double)4.0F, (double)1.0F, (double)40.0F, (double)1.0F));
   public final BooleanSetting forceTotem = (BooleanSetting)this.addSetting(new BooleanSetting("Force Totem", "Replace non-totem offhand items instead of only filling an empty slot", false));
   public final BooleanSetting hotbarTotem = (BooleanSetting)this.addSetting(new BooleanSetting("Hotbar Totem", "Also keep a totem in the selected hotbar slot", false));
   public final SliderSetting hotbarSlot = (SliderSetting)this.addSetting(new SliderSetting("Hotbar Slot", "Hotbar slot (1-9) to keep a totem in", (double)1.0F, (double)1.0F, (double)9.0F, (double)1.0F));
   public final SliderSetting hotbarDelay = (SliderSetting)this.addSetting(new SliderSetting("Hotbar Delay", "Ticks between hotbar totem moves", (double)4.0F, (double)1.0F, (double)40.0F, (double)1.0F));
   private int tickCounter;

   public AutoInventoryTotemModule() {
      super("Auto Inv Totem", "Moves totems only while inventory (E) is open — click-based, not world-auto", Category.COMBAT);
   }

   protected void onEnable() {
      this.tickCounter = 0;
   }

   protected void onDisable() {
      this.tickCounter = 0;
   }

   public void onTick() {
      Minecraft client = Minecraft.getInstance();
      if (client.player == null || client.gameMode == null || !InventoryHelper.allowTotemAutomation(client)) {
         return;
      }
      if (!(client.screen instanceof InventoryScreen)) {
         return;
      }
      ++this.tickCounter;
      int wait = hotbarTotem.get() && needsHotbarWork(client) && !needsOffhandWork(client)
            ? hotbarDelay.getInt() : delay.getInt();
      if (this.tickCounter < wait) {
         return;
      }
      this.tickCounter = 0;
      if (hotbarTotem.get() && needsHotbarWork(client)) {
         int source = findTotemInMainInventory(client);
         if (source != -1) {
            int hotbarIndex = hotbarSlot.getInt() - 1;
            if (hotbarIndex >= 0 && hotbarIndex <= 8) {
               performHotbarSwap(client, source, hotbarIndex);
            }
         }
      } else if (needsOffhandWork(client)) {
         int totemIdx = findTotemForOffhand(client);
         if (totemIdx != -1) {
            performOffhandSwap(client, totemIdx);
         }
      }
   }

   private boolean needsOffhandWork(net.minecraft.client.Minecraft client) {
      boolean hasTotemOffhand = client.player.getOffhandItem().is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
      return (Boolean)this.forceTotem.get() || !hasTotemOffhand;
   }

   private boolean needsHotbarWork(net.minecraft.client.Minecraft client) {
      if (!(Boolean)this.hotbarTotem.get()) {
         return false;
      } else {
         int slot = this.hotbarSlot.getInt() - 1;
         return !client.player.getInventory().getItem(slot).is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
      }
   }

   private static int findTotemInMainInventory(net.minecraft.client.Minecraft client) {
      for(int i = 9; i < 36; ++i) {
         if (client.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
            return i;
         }
      }

      return -1;
   }

   private static int findTotemInHotbar(net.minecraft.client.Minecraft client) {
      for(int i = 0; i < 9; ++i) {
         if (client.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
            return i;
         }
      }

      return -1;
   }

   private static int findTotemForOffhand(net.minecraft.client.Minecraft client) {
      int main = findTotemInMainInventory(client);
      return main != -1 ? main : findTotemInHotbar(client);
   }

   private static int toScreenSlot(int invIndex) {
      return invIndex < 9 ? invIndex + 36 : invIndex;
   }

   /** Single atomic SWAP — see {@link InventoryHelper#OFFHAND_SWAP_BUTTON}. */
   private void performOffhandSwap(net.minecraft.client.Minecraft client, int totemInvIndex) {
      client.gameMode.handleInventoryMouseClick(
            client.player.containerMenu.containerId,
            toScreenSlot(totemInvIndex),
            InventoryHelper.OFFHAND_SWAP_BUTTON,
            net.minecraft.world.inventory.ClickType.SWAP,
            client.player);
   }

   private void performHotbarSwap(net.minecraft.client.Minecraft client, int sourceInvIndex, int hotbarIndex) {
      int syncId = client.player.containerMenu.containerId;
      client.gameMode.handleInventoryMouseClick(syncId, InventoryHelper.toScreenSlot(sourceInvIndex), hotbarIndex, net.minecraft.world.inventory.ClickType.SWAP, client.player);
   }
}
