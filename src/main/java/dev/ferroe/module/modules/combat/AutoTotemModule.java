package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.InventoryHelper;
import net.minecraft.world.item.Items;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

public class AutoTotemModule extends Module {
   public final SliderSetting delay = (SliderSetting)this.addSetting(new SliderSetting("Delay", "Ticks between offhand refills", 4.0, 1.0, 40.0, 1.0));
   public final BooleanSetting forceTotem = (BooleanSetting)this.addSetting(new BooleanSetting("Force Totem", "Replace a non-totem offhand item instead of only filling an empty slot", false));
   public final BooleanSetting hotbarTotem = (BooleanSetting)this.addSetting(new BooleanSetting("Hotbar Totem", "Also keep a spare totem in a hotbar slot", false));
   public final SliderSetting hotbarSlot = (SliderSetting)this.addSetting(new SliderSetting("Hotbar Slot", "Hotbar slot to stock with the spare", 1.0, 1.0, 9.0, 1.0));
   public final SliderSetting hotbarDelay = (SliderSetting)this.addSetting(new SliderSetting("Hotbar Delay", "Ticks between hotbar refills", 4.0, 1.0, 40.0, 1.0));
   private int tickCounter;

   public AutoTotemModule() {
      super("Auto Totem", "Keeps a totem in your offhand, with an optional hotbar spare", Category.COMBAT);
   }

   protected void onEnable() {
      this.tickCounter = 0;
   }

   protected void onDisable() {
      this.tickCounter = 0;
   }

   public void onTick() {
      Minecraft client = Minecraft.getInstance();
      if (client.player == null || client.gameMode == null || !canRun(client)) {
         return;
      }
      ++this.tickCounter;
      int wait = hotbarTotem.get() && needsHotbarWork(client) && !needsOffhandWork(client)
            ? hotbarDelay.getInt() : delay.getInt();
      if (this.tickCounter < wait) {
         return;
      }
      this.tickCounter = 0;
      var player = client.player;
      int configuredHotbar = hotbarSlot.getInt() - 1;

      // Offhand first, always. A totem in the hotbar saves nothing if the
      // offhand is empty when you get hit.
      if (needsOffhandWork(client)) {
         int source = findTotem(client, 0, 36);
         if (source != -1 && InventoryHelper.swapToOffhand(source)) {
            return;
         }
         // Container open (chest/shulker): the SWAP click would hit the wrong
         // slot, so fall back to the hotbar-select + offhand-key route.
         int hotbarTotemSlot = findTotem(client, 0, 9);
         if (hotbarTotemSlot != -1) {
            InventoryHelper.selectHotbarSlot(hotbarTotemSlot);
            if (player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
               InventoryHelper.swapOffhand();
            }
            return;
         }
      }

      if (hotbarTotem.get() && needsHotbarWork(client)) {
         int source = findTotem(client, 9, 36);
         if (source != -1 && canContainerClick(client)) {
            InventoryHelper.swapInventoryToHotbar(source, configuredHotbar);
         }
      }
   }

   /** First totem in {@code [from, to)} of the player inventory, or -1. */
   private static int findTotem(Minecraft client, int from, int to) {
      for (int i = from; i < to; ++i) {
         if (client.player.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) {
            return i;
         }
      }
      return -1;
   }

   private static boolean canRun(Minecraft client) {
      if (!InventoryHelper.allowTotemAutomation(client)) {
         return false;
      }
      return client.screen == null || client.screen instanceof InventoryScreen;
   }

   private static boolean canContainerClick(net.minecraft.client.Minecraft client) {
      return client.screen != null || !isMoving(client);
   }

   private static boolean isMoving(net.minecraft.client.Minecraft client) {
      if (client.player == null) {
         return false;
      } else if (!client.options.keyUp.isDown() && !client.options.keyDown.isDown() && !client.options.keyLeft.isDown() && !client.options.keyRight.isDown() && !client.options.keyJump.isDown() && !client.player.isSprinting() && !client.player.isShiftKeyDown()) {
         double vx = client.player.getDeltaMovement().x;
         double vz = client.player.getDeltaMovement().z;
         return vx * vx + vz * vz > 0.0025;
      } else {
         return true;
      }
   }

   private boolean needsOffhandWork(net.minecraft.client.Minecraft client) {
      net.minecraft.world.item.ItemStack offhand = client.player.getOffhandItem();
      if (offhand.is(Items.TOTEM_OF_UNDYING)) {
         return false;
      }
      // Default only fills an empty offhand; Force Totem also evicts whatever
      // is already there (a shield, say).
      return offhand.isEmpty() || this.forceTotem.get();
   }

   private boolean needsHotbarWork(net.minecraft.client.Minecraft client) {
      if (!(Boolean)this.hotbarTotem.get()) {
         return false;
      } else {
         int slot = this.hotbarSlot.getInt() - 1;
         return !client.player.getInventory().getItem(slot).is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
      }
   }


}
