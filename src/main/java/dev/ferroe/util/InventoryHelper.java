package dev.ferroe.util;

import java.util.function.Predicate;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.GameType;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;

public final class InventoryHelper {
   private InventoryHelper() {
   }

   private static net.minecraft.client.Minecraft mc() {
      return net.minecraft.client.Minecraft.getInstance();
   }

   public static int toScreenSlot(int invIndex) {
      return invIndex < 9 ? invIndex + 36 : invIndex;
   }

   public static void selectHotbarSlot(int slot) {
      net.minecraft.client.Minecraft mc = mc();
      if (slot >= 0 && slot <= 8 && mc.player != null) {
         if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            if (mc.getConnection() != null) {
               mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(slot));
            }

         }
      }
   }

   public static void swapOffhand() {
      net.minecraft.client.Minecraft mc = mc();
      if (mc.player != null && mc.getConnection() != null) {
         mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.DOWN));
      }
   }

   /**
    * Offhand-swap button for {@link net.minecraft.world.inventory.ClickType#SWAP}.
    * Vanilla treats 0-8 as hotbar targets and this one value as the offhand.
    */
   public static final int OFFHAND_SWAP_BUTTON = 40;

   /**
    * Move an inventory slot straight into the offhand with one SWAP click.
    * Works without selecting a hotbar slot first, so it beats the
    * select-then-F dance on both speed and reliability. Only valid while the
    * player's own inventory menu is the open container — a chest or shulker
    * menu renumbers the slots and the click would land somewhere else.
    */
   public static boolean swapToOffhand(int invIndex) {
      net.minecraft.client.Minecraft mc = mc();
      if (mc.player == null || mc.gameMode == null || invIndex < 0 || invIndex > 35) {
         return false;
      }
      if (mc.player.containerMenu != mc.player.inventoryMenu) {
         return false;
      }
      mc.gameMode.handleInventoryMouseClick(
            mc.player.inventoryMenu.containerId,
            toScreenSlot(invIndex),
            OFFHAND_SWAP_BUTTON,
            net.minecraft.world.inventory.ClickType.SWAP,
            mc.player);
      return true;
   }

   public static void swapInventoryToHotbar(int invIndex, int hotbarIndex) {
      net.minecraft.client.Minecraft mc = mc();
      if (mc.player != null && mc.gameMode != null) {
         if (invIndex >= 9 && invIndex <= 35 && hotbarIndex >= 0 && hotbarIndex <= 8) {
            mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, toScreenSlot(invIndex), hotbarIndex, net.minecraft.world.inventory.ClickType.SWAP, mc.player);
         }
      }
   }

   public static void swap(int slot) {
      selectHotbarSlot(slot);
   }

   public static net.minecraft.world.InteractionHand handHolding(net.minecraft.world.item.Item item) {
      net.minecraft.client.player.LocalPlayer player = mc().player;
      if (player == null) {
         return null;
      } else if (player.getMainHandItem().is(item)) {
         return net.minecraft.world.InteractionHand.MAIN_HAND;
      } else {
         return player.getOffhandItem().is(item) ? net.minecraft.world.InteractionHand.OFF_HAND : null;
      }
   }

   public static int getHotbarSlot(net.minecraft.world.item.Item item) {
      net.minecraft.client.player.LocalPlayer player = mc().player;
      if (player == null) {
         return -1;
      } else {
         for(int i = 0; i < 9; ++i) {
            if (player.getInventory().getItem(i).is(item)) {
               return i;
            }
         }

         return -1;
      }
   }

   public static int findItemSlot(net.minecraft.world.item.Item item) {
      net.minecraft.client.player.LocalPlayer player = mc().player;
      if (player == null) {
         return -1;
      } else {
         for(int i = 0; i < 36; ++i) {
            if (player.getInventory().getItem(i).is(item)) {
               return i;
            }
         }

         return -1;
      }
   }

   public static boolean swapToItem(net.minecraft.world.item.Item item) {
      int slot = getHotbarSlot(item);
      if (slot < 0) {
         return false;
      } else {
         selectHotbarSlot(slot);
         return true;
      }
   }

   /** Prefer maces with Wind Burst / Breach when those toggles are on. */
   public static int findMaceSlot(boolean preferWindBurst, boolean preferBreach) {
      LocalPlayer player = mc().player;
      if (player == null) {
         return -1;
      }
      int bestSlot = -1;
      int bestScore = Integer.MIN_VALUE;
      for (int i = 0; i < 9; ++i) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!stack.is(Items.MACE)) {
            continue;
         }
         int score = 1;
         if (preferWindBurst && hasEnchantment(stack, "wind_burst")) {
            score += 10;
         }
         if (preferBreach && hasEnchantment(stack, "breach")) {
            score += 6;
         }
         if (score > bestScore) {
            bestScore = score;
            bestSlot = i;
         }
      }
      return bestSlot;
   }

   public static boolean swapToMace(boolean preferWindBurst, boolean preferBreach) {
      int slot = findMaceSlot(preferWindBurst, preferBreach);
      if (slot < 0) {
         return false;
      }
      selectHotbarSlot(slot);
      return true;
   }

   private static boolean hasEnchantment(ItemStack stack, String path) {
      var enchants = stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
            net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
      for (var holder : enchants.keySet()) {
         var key = holder.unwrapKey();
         if (key.isPresent() && path.equals(key.get().identifier().getPath())) {
            return true;
         }
      }
      return false;
   }

   public static boolean swapToStack(Predicate predicate) {
      net.minecraft.client.player.LocalPlayer player = mc().player;
      if (player == null) {
         return false;
      } else {
         for(int i = 0; i < 9; ++i) {
            if (predicate.test(player.getInventory().getItem(i))) {
               selectHotbarSlot(i);
               return true;
            }
         }

         return false;
      }
   }

   public static int findEmptyHotbarSlot() {
      net.minecraft.client.player.LocalPlayer player = mc().player;
      if (player == null) {
         return -1;
      } else {
         for(int i = 0; i < 9; ++i) {
            if (player.getInventory().getItem(i).isEmpty()) {
               return i;
            }
         }

         return -1;
      }
   }

   /** Totem modules must not touch creative-menu items or spectator inventories. */
   public static boolean allowTotemAutomation(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player == null || mc.gameMode == null) {
         return false;
      }
      if (player.getAbilities().instabuild) {
         return false;
      }
      return mc.gameMode.getPlayerMode() != GameType.SPECTATOR;
   }

   public static boolean isPlayerInventorySlot(Slot slot) {
      return slot != null && slot.index >= 0 && slot.index <= 35;
   }
}
