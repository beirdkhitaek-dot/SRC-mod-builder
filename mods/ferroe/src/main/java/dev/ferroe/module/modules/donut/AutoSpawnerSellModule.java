package dev.ferroe.module.modules.donut;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * DonutSMP spawner bone dropper + order sell — opens spawner GUI, drops bones, then uses
 * {@code /order Bones} (not {@code /sell spawner}, which does not exist).
 */
public class AutoSpawnerSellModule extends Module {
   public final SliderSetting dropDelay = addSetting(new SliderSetting(
         "Drop Delay", "Ticks between bone drops", 20.0, 0.0, 200.0, 1.0));
   public final SliderSetting pageAmount = addSetting(new SliderSetting(
         "Pages", "Spawner pages to drop before selling", 2.0, 1.0, 10.0, 1.0));
   public final SliderSetting pageSwitchDelay = addSetting(new SliderSetting(
         "Page Delay", "Ticks between spawner page switches", 80.0, 0.0, 200.0, 5.0));

   private int tickDelay;
   private int pagesDropped;
   private boolean processing;
   private boolean selling;
   private int useHoldTicks;

   public AutoSpawnerSellModule() {
      super("Auto Spawner Sell", "Drop spawner bones then sell via /order", Category.DONUT);
   }

   @Override
   protected void onEnable() {
      resetState();
   }

   @Override
   protected void onDisable() {
      resetState();
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || mc.getConnection() == null) {
         return;
      }

      if (tickDelay > 0) {
         --tickDelay;
         return;
      }

      if (pagesDropped >= pageAmount.getInt()) {
         selling = true;
         pagesDropped = 0;
         tickDelay = 40;
         return;
      }

      AbstractContainerMenu menu = player.containerMenu;
      if (selling) {
         handleSelling(mc, player, menu);
      } else {
         handleDropping(mc, player, menu);
      }
   }

   private void handleSelling(Minecraft mc, LocalPlayer player, AbstractContainerMenu menu) {
      if (!(mc.screen instanceof ContainerScreen) || menu == null) {
         mc.player.connection.sendCommand("order " + orderItemName(mc));
         tickDelay = 20;
         return;
      }

      int rows = menu.slots.size() / 9;
      if (rows == 6 && menu.slots.size() > 47) {
         ItemStack stack = menu.slots.get(47).getItem();
         if (stack.isEmpty()) {
            tickDelay = 2;
            player.closeContainer();
            selling = false;
            return;
         }
         mc.gameMode.handleInventoryMouseClick(menu.containerId, 47, 1, ClickType.QUICK_MOVE, player);
         tickDelay = 5;
         return;
      }

      player.closeContainer();
      tickDelay = 20;
   }

   private void handleDropping(Minecraft mc, LocalPlayer player, AbstractContainerMenu menu) {
      if (!(mc.screen instanceof ContainerScreen) || menu == null) {
         if (useHoldTicks < 4) {
            mc.options.keyUse.setDown(true);
            ++useHoldTicks;
         } else {
            mc.options.keyUse.setDown(false);
            useHoldTicks = 0;
         }
         tickDelay = 5;
         return;
      }
      useHoldTicks = 0;

      boolean allBones = true;
      for (var slot : menu.slots) {
         ItemStack stack = slot.getItem();
         if (!stack.isEmpty() && !stack.is(Items.BONE)) {
            allBones = false;
            break;
         }
      }

      if (allBones && menu.slots.size() > 52) {
         mc.gameMode.handleInventoryMouseClick(menu.containerId, 52, 1, ClickType.THROW, player);
         processing = true;
         tickDelay = pageSwitchDelay.getInt();
         ++pagesDropped;
         return;
      }

      if (processing) {
         processing = false;
         if (menu.slots.size() > 50) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, 50, 0, ClickType.PICKUP, player);
         }
         tickDelay = 20;
         return;
      }

      processing = false;
      if (menu.slots.size() > 45) {
         mc.gameMode.handleInventoryMouseClick(menu.containerId, 45, 1, ClickType.THROW, player);
      }
      tickDelay = dropDelay.getInt();
   }

   private static String orderItemName(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player == null) {
         return "Bones";
      }
      for (int i = 0; i < player.getInventory().getContainerSize(); ++i) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!stack.isEmpty() && stack.is(Items.BONE)) {
            return "Bones";
         }
      }
      return "Bones";
   }

   private void resetState() {
      tickDelay = 0;
      pagesDropped = 0;
      processing = false;
      selling = false;
      useHoldTicks = 0;
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         mc.options.keyUse.setDown(false);
      }
   }
}
