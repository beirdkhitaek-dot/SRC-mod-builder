package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import org.lwjgl.glfw.GLFW;

public class ElytraSwapModule extends Module {
   public final KeybindSetting activateKey = (KeybindSetting)this.addSetting(new KeybindSetting("Activate Key", "Key that toggles between elytra and chestplate", 71));
   public final SliderSetting swapDelay = (SliderSetting)this.addSetting(new SliderSetting("Swap Delay", "Ticks to wait before performing the swap", (double)0.0F, (double)0.0F, (double)20.0F, (double)1.0F));
   public final BooleanSetting switchBack = (BooleanSetting)this.addSetting(new BooleanSetting("Switch Back", "Automatically swap back after a delay", true));
   public final SliderSetting switchDelay = (SliderSetting)this.addSetting(new SliderSetting("Switch Delay", "Ticks before switching back to the previous chest item", (double)0.0F, (double)0.0F, (double)20.0F, (double)1.0F));
   public final BooleanSetting moveToSlot = (BooleanSetting)this.addSetting(new BooleanSetting("Move To Slot", "Move the swapped item into the configured elytra slot", true));
   public final SliderSetting elytraSlot = (SliderSetting)this.addSetting(new SliderSetting("Elytra Slot", "Inventory slot (1-9) to store the elytra in", (double)9.0F, (double)1.0F, (double)9.0F, (double)1.0F));
   private boolean keyWasDown;
   private int tickCounter;
   private boolean waitingForSwap;
   private boolean waitingForSwitchBack;

   public ElytraSwapModule() {
      super("Elytra Swap", "Swap between Elytra and Chestplate with a keybind", Category.COMBAT);
   }

   protected void onEnable() {
      this.resetState();
   }

   protected void onDisable() {
      this.resetState();
   }

   public void onTick() {
      net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
      if (client.player != null && client.gameMode != null) {
         if (this.waitingForSwap) {
            ++this.tickCounter;
            if (this.tickCounter >= this.swapDelay.getInt()) {
               this.performSwap(client);
               this.waitingForSwap = false;
               if ((Boolean)this.switchBack.get()) {
                  this.waitingForSwitchBack = true;
                  this.tickCounter = 0;
               }
            }
         } else if (this.waitingForSwitchBack) {
            ++this.tickCounter;
            if (this.tickCounter >= this.switchDelay.getInt()) {
               this.performSwap(client);
               this.waitingForSwitchBack = false;
            }
         } else {
            int key = (Integer)this.activateKey.get();
            if (key != -1) {
               long handle = client.getWindow().handle();
               boolean pressed = key <= 7 ? GLFW.glfwGetMouseButton(handle, key) == 1 : GLFW.glfwGetKey(handle, key) == 1;
               if (pressed && !this.keyWasDown) {
                  this.waitingForSwap = true;
                  this.tickCounter = 0;
               }

               this.keyWasDown = pressed;
            }
         }

      }
   }

   private void performSwap(net.minecraft.client.Minecraft client) {
      net.minecraft.world.item.ItemStack chestSlot = client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
      boolean wearingElytra = chestSlot.is(net.minecraft.world.item.Items.ELYTRA);
      int targetSlot = -1;
      if (wearingElytra) {
         for(int i = 0; i < 36; ++i) {
            net.minecraft.world.item.ItemStack stack = client.player.getInventory().getItem(i);
            net.minecraft.world.item.equipment.Equippable equippable = (net.minecraft.world.item.equipment.Equippable)stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
            if (equippable != null && equippable.slot() == net.minecraft.world.entity.EquipmentSlot.CHEST && !stack.is(net.minecraft.world.item.Items.ELYTRA)) {
               targetSlot = i;
               break;
            }
         }
      } else {
         if ((Boolean)this.moveToSlot.get()) {
            int slotIdx = this.elytraSlot.getInt() - 1;
            net.minecraft.world.item.ItemStack stack = client.player.getInventory().getItem(slotIdx);
            if (stack.is(net.minecraft.world.item.Items.ELYTRA)) {
               targetSlot = slotIdx;
            }
         }

         if (targetSlot == -1) {
            for(int i = 0; i < 36; ++i) {
               if (client.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.ELYTRA)) {
                  targetSlot = i;
                  break;
               }
            }
         }
      }

      if (targetSlot != -1) {
         int screenSlot = targetSlot < 9 ? targetSlot + 36 : targetSlot;
         int armorScreenSlot = 6;
         client.gameMode.handleInventoryMouseClick(client.player.containerMenu.containerId, screenSlot, 0, net.minecraft.world.inventory.ClickType.PICKUP, client.player);
         client.gameMode.handleInventoryMouseClick(client.player.containerMenu.containerId, armorScreenSlot, 0, net.minecraft.world.inventory.ClickType.PICKUP, client.player);
         client.gameMode.handleInventoryMouseClick(client.player.containerMenu.containerId, screenSlot, 0, net.minecraft.world.inventory.ClickType.PICKUP, client.player);
      }

   }

   private void resetState() {
      this.keyWasDown = false;
      this.tickCounter = 0;
      this.waitingForSwap = false;
      this.waitingForSwitchBack = false;
   }
}
