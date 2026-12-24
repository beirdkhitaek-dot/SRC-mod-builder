package com.petey.addon.modules;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

final class SupplyAndSellManager {
   private int state;
   private int stateTicks;
   private int waitSubTicks;
   private int preBuyItemCount;
   private int idleCheckTimer = 35;
   private int xpBottlesThrown;
   private int xpBoughtThisMendCycle;
   private int savedSlotBeforeMend = -1;
   private int lastClickedAhSlot = -1;
   private int offhandMendPickSlot = -1;
   private int refillSrcSlot = -1;
   private int refillHotbarSlot = -1;
   private String refillItemName = "";
   private boolean warnedNoBlocks;
   private AutoBuyCategory pendingBuyCategory;
   private final int[] categoryCooldownUntilTick = new int[((AutoBuyCategory[])AutoBuyCategory.values()).length];
   private int tickCounter;
   boolean forceSellWhenFull;
   boolean pauseBuying;
   private int sellCooldownUntilTick;
   private boolean needsMending;
   private final ConcurrentLinkedQueue serverChatQueue = new ConcurrentLinkedQueue();
   static final String[] DEFAULT_SELL_LIST = new String[]{
      "minecraft:deepslate",
      "minecraft:cobbled_deepslate",
      "minecraft:stone",
      "minecraft:cobblestone",
      "minecraft:tuff",
      "minecraft:granite",
      "minecraft:diorite",
      "minecraft:andesite",
      "minecraft:calcite",
      "minecraft:smooth_basalt",
      "minecraft:dripstone_block",
      "minecraft:dirt",
      "minecraft:grass_block",
      "minecraft:podzol",
      "minecraft:gravel",
      "minecraft:clay",
      "minecraft:moss_block",
      "minecraft:sand",
      "minecraft:sandstone",
      "#minecraft:coal_ores",
      "#minecraft:copper_ores",
      "#minecraft:iron_ores",
      "#minecraft:gold_ores",
      "#minecraft:redstone_ores",
      "#minecraft:lapis_ores",
      "#minecraft:diamond_ores",
      "#minecraft:emerald_ores",
      "minecraft:coal",
      "minecraft:raw_copper",
      "minecraft:raw_iron",
      "minecraft:raw_gold",
      "minecraft:redstone",
      "minecraft:lapis_lazuli",
      "minecraft:diamond",
      "minecraft:emerald",
      "minecraft:sculk",
      "#minecraft:terracotta",
      "minecraft:snow_block",
      "minecraft:snowball",
      "minecraft:ice",
      "minecraft:packed_ice",
      "minecraft:blue_ice",
      "#minecraft:leaves",
      "#minecraft:logs"
   };
   private boolean warnedInventoryFull;
   private int soldStacksCount;
   private String sellChatResult;
   private final IntOpenHashSet soldSlotIndices = new IntOpenHashSet();

   boolean isBusy() {
      return (this.state != 0);
   }

   void triggerImmediateCheck() {
      if (this.state == 0) {
         this.idleCheckTimer = 40;
      }
   }

   void onChatMessage(String var1) {
      if ((this.state == 2 || this.state == 3 || this.state >= 20 && this.state <= 22) && var1 != null && var1.length() < 200) {
         this.serverChatQueue.add(var1);
      }
   }

   void reset(MinecraftClient var1) {
      ClientPlayerEntity var2 = var1.player;
      if (var2 != null && (this.state >= 2 && this.state <= 3 || this.state == 21) && var2.currentScreenHandler != var2.playerScreenHandler) {
         var2.closeHandledScreen();
      }

      if (var2 != null && this.offhandMendPickSlot >= 0) {
         var2.getInventory().setSelectedSlot(this.offhandMendPickSlot);
         var2.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.offhandMendPickSlot));
         var2.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
      }

      this.offhandMendPickSlot = -1;
      if (var2 != null && this.savedSlotBeforeMend >= 0) {
         var2.getInventory().setSelectedSlot(this.savedSlotBeforeMend);
      }

      this.state = this.stateTicks = this.waitSubTicks = 0;
      this.idleCheckTimer = 35;
      this.savedSlotBeforeMend = -1;
      this.pendingBuyCategory = null;
      this.needsMending = false;
      this.warnedNoBlocks = false;
      this.warnedInventoryFull = false;
      this.soldSlotIndices.clear();
      this.serverChatQueue.clear();
   }

   private static int countItem(PlayerInventory var0, Item var1) {
      int var2 = 0;

      for (int var3 = 0; var3 < var0.size(); var3++) {
         if (var0.getStack(var3).isOf(var1)) {
            var2 += var0.getStack(var3).getCount();
         }
      }

      return var2;
   }

   private static int findHotbarItem(PlayerInventory var0, Item var1) {
      for (int var2 = 0; var2 < PlayerInventory.getHotbarSize(); var2++) {
         if (var0.getStack(var2).isOf(var1)) {
            return var2;
         }
      }

      return -1;
   }

   private static boolean isPickaxe(ItemStack var0) {
      return var0.isIn(ItemTags.PICKAXES);
   }

   private static double getDurabilityRatio(ItemStack var0) {
      return !var0.isEmpty() && var0.isDamageable() ? 1.0 - (double)var0.getDamage() / var0.getMaxDamage() : 1.0;
   }

   private static boolean hasMending(ClientPlayerEntity var0, ItemStack var1) {
      if (!var1.isEmpty() && var1.isDamageable()) {
         Optional var2 = var0.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.MENDING);
         return (var2.isPresent() && EnchantmentHelper.getLevel((RegistryEntry)var2.get(), var1) > 0);
      } else {
         return false;
      }
   }

   private static ItemStack findMendableGear(ClientPlayerEntity var0, double var1) {
      PlayerInventory var3 = var0.getInventory();
      ItemStack var4 = var0.getOffHandStack();
      if (isPickaxe(var4) && getDurabilityRatio(var4) < var1 && hasMending(var0, var4)) {
         return var4;
      } else {
         for (int var5 = 0; var5 < PlayerInventory.getHotbarSize(); var5++) {
            ItemStack var6 = var3.getStack(var5);
            if (isPickaxe(var6) && getDurabilityRatio(var6) < var1 && hasMending(var0, var6)) {
               return var6;
            }
         }

         ItemStack var7 = var0.getEquippedStack(EquipmentSlot.CHEST);
         return getDurabilityRatio(var7) < var1 && hasMending(var0, var7) ? var7 : ItemStack.EMPTY;
      }
   }

   boolean tick(MinecraftClient var1, ClientPlayerEntity var2, boolean var3, boolean var4, Predicate<ItemStack> var5, Predicate<ItemStack> var6, InventoryEventSink var7) {
      this.tickCounter++;
      PlayerInventory var8 = var2.getInventory();
      if (this.state >= 20 && this.state <= 22) {
         return this.tickSellState(var1, var2, var5, var6, var7);
      } else if (this.state == 0) {
         if (++this.idleCheckTimer >= 40 && var1.currentScreen == null && var2.currentScreenHandler == var2.playerScreenHandler) {
            this.idleCheckTimer = 0;
            if (this.tryStartHotbarRefill(var1, var2, var3, var5, var7)) {
               return true;
            } else {
               this.needsMending = var4 && !findMendableGear(var2, this.needsMending ? 0.9 : 0.25).isEmpty();
               if (this.needsMending && findHotbarItem(var8, Items.EXPERIENCE_BOTTLE) >= 0) {
                  this.state = 10;
                  this.stateTicks = this.xpBottlesThrown = 0;
                  this.savedSlotBeforeMend = var8.getSelectedSlot();
                  var7.logEvent(
                     "mend",
                     String.format(
                        Locale.ROOT,
                        "%.0f%% left of %s",
                        getDurabilityRatio(findMendableGear(var2, 0.9)) * 100.0,
                        findMendableGear(var2, 0.9).getName().getString()
                     ),
                     -3133673470092109671L
                  );
                  return true;
               } else {
                  if (!this.needsMending) {
                     this.xpBoughtThisMendCycle = 0;
                  }

                  if (this.forceSellWhenFull
                     && this.tickCounter >= this.sellCooldownUntilTick
                     && var8.getEmptySlot() < 0
                     && !findSellableSlots(var8, var5, var6).isEmpty()) {
                     this.pendingBuyCategory = null;
                     this.stateTicks = this.waitSubTicks = 0;
                     this.state = 20;
                     return true;
                  } else if (this.pauseBuying) {
                     return false;
                  } else {
                     for (AutoBuyCategory var49 : AutoBuyCategory.values()) {
                        if (this.tickCounter >= this.categoryCooldownUntilTick[var49.ordinal()]
                           && (var49 != AutoBuyCategory.ROCKET || var3)
                           && (var49 != AutoBuyCategory.XP || this.needsMending && this.xpBoughtThisMendCycle < 3)
                           && countItem(var8, var49.item) <= var49.buyBelowCount) {
                           this.pendingBuyCategory = var49;
                           this.stateTicks = this.waitSubTicks = 0;
                           this.lastClickedAhSlot = -1;
                           if (var8.getEmptySlot() >= 0) {
                              this.state = 1;
                              return true;
                           }

                           if (!findSellableSlots(var8, var5, var6).isEmpty()) {
                              this.state = 20;
                              return true;
                           }

                           this.pendingBuyCategory = null;
                           if (!this.warnedInventoryFull) {
                              this.warnedInventoryFull = true;
                              String var15 = var49.displayName;
                              var7.logEvent("full", "no room for " + var15 + " and nothing on the Sell List to sell", -3133673470092109671L);
                              String var16 = var49.displayName;
                              var7.notifyUser("Inventory full: no room for " + var16 + ", and nothing on the Sell List to sell.", true, -9023677984839489946L);
                           }
                        }
                     }

                     return false;
                  }
               }
            }
         } else {
            return false;
         }
      } else {
         this.stateTicks++;
         if (this.state == 1) {
            if (this.stateTicks <= 2 && var2.getVelocity().horizontalLengthSquared() > 1.0E-4) {
               if (++this.waitSubTicks > 100) {
                  this.state = 0;
                  this.pendingBuyCategory = null;
                  return false;
               } else {
                  this.stateTicks = 0;
                  return true;
               }
            } else if (this.stateTicks <= 2) {
               if (this.stateTicks == 2) {
                  this.serverChatQueue.clear();
                  var2.networkHandler.sendChatCommand(this.pendingBuyCategory.ahCommand);
                  String var56 = this.pendingBuyCategory.ahCommand;
                  int var17 = countItem(var8, this.pendingBuyCategory.item);
                  String var18 = var56;
                  var7.logEvent("buy", "/" + var18 + " (" + var17 + " left)", -3133673470092109671L);
               }

               return true;
            } else if (isAuctionScreenOpen(var1, var2)) {
               this.state = 2;
               this.stateTicks = this.waitSubTicks = 0;
               return true;
            } else {
               if (this.stateTicks > 60) {
                  this.failBuy(var2, var7, "the Auction screen never opened");
               }

               return true;
            }
         } else if (this.state == 2) {
            if (!isAuctionScreenOpen(var1, var2)) {
               if (this.stateTicks > 60) {
                  this.failBuy(var2, var7, "the Auction screen went away");
               }

               return true;
            } else if (this.stateTicks < 4) {
               return true;
            } else {
               ScreenHandler var38 = var2.currentScreenHandler;
               int var42 = var38.slots.size() - 36;
               ArrayList var45 = new ArrayList();
               ArrayList var48 = new ArrayList();

               for (int var51 = 0; var51 < var42 - 9; var51++) {
                  ItemStack var14 = var38.getSlot(var51).getStack();
                  if (var14.isOf(this.pendingBuyCategory.item) && (!this.pendingBuyCategory.requireFullStack || var14.getCount() == var14.getMaxCount())) {
                     var45.add(var51);
                     if (var51 >= 9 && var51 != this.lastClickedAhSlot) {
                        var48.add(var51);
                     }
                  }
               }

               ArrayList var52 = !var48.isEmpty() ? var48 : var45;
               if (var52.isEmpty()) {
                  if (this.stateTicks > 30) {
                     this.failBuy(var2, var7, "no listing of it on the page");
                  }

                  return true;
               } else {
                  int var53 = (Integer)var52.get(ThreadLocalRandom.current().nextInt(var52.size()));
                  this.lastClickedAhSlot = var53;
                  this.preBuyItemCount = countItem(var8, this.pendingBuyCategory.item);
                  this.serverChatQueue.clear();
                  var1.interactionManager.clickSlot(var38.syncId, var53, 0, SlotActionType.PICKUP, var2);
                  this.state = 3;
                  this.stateTicks = 0;
                  return true;
               }
            }
         } else if (this.state == 3) {
            String var37 = null;
            String var41 = null;
            byte var44 = 0;

            String var12;
            while ((var12 = (String)this.serverChatQueue.poll()) != null) {
               String var13 = var12.toLowerCase(Locale.ROOT);
               if (var13.contains("you bought")) {
                  var37 = var12.trim();
               } else if (var13.contains("already bought")) {
                  var44 = 1;
               } else if (var13.contains("enough") || var13.contains("afford") || var13.contains("insufficient") || var13.contains("inventory is full")) {
                  var41 = var12.trim();
               }
            }

            int var47 = countItem(var8, this.pendingBuyCategory.item);
            if (var37 == null && var47 <= this.preBuyItemCount) {
               if (var41 != null) {
                  this.failBuy(var2, var7, "the server said: " + var41);
                  return true;
               } else {
                  if (var44 != 0 || this.stateTicks > 25) {
                     if (++this.waitSubTicks >= 14) {
                        String var10003;
                        if (var44 != 0) {
                           int var29 = this.waitSubTicks;
                           var10003 = var29 + " listings in a row were already bought by someone else";
                        } else {
                           int var30 = this.waitSubTicks;
                           var10003 = "clicked " + var30 + " listings and the server said nothing";
                        }

                        this.failBuy(var2, var7, var10003);
                     } else {
                        this.state = 2;
                        this.stateTicks = 0;
                     }
                  }

                  return true;
               }
            } else if (var47 <= this.preBuyItemCount && this.stateTicks < 12) {
               this.serverChatQueue.add(var37);
               return true;
            } else {
               String var10000;
               if (var37 != null) {
                  var10000 = var37;
               } else {
                  int var54 = var47 - this.preBuyItemCount;
                  String var19 = this.pendingBuyCategory.displayName;
                  int var20 = var54;
                  var10000 = "You bought " + var20 + " " + var19;
               }

               String var50 = var10000;
               String var10004 = this.pendingBuyCategory.displayName;
               String var21 = var47 > this.preBuyItemCount ? "" : " (NOT in the inventory yet)";
               String var22 = var10004;
               var7.logEvent("bought", var50 + "; now " + var47 + " " + var22 + var21, -3133673470092109671L);
               String var25 = this.pendingBuyCategory.displayName;
               var7.notifyUser(var50 + ". Now " + var47 + " " + var25 + ".", false, -9023677984839489946L);
               if (this.pendingBuyCategory == AutoBuyCategory.XP) {
                  this.xpBoughtThisMendCycle++;
               }

               if (var47 < this.pendingBuyCategory.targetCount && !this.pendingBuyCategory.requireFullStack && var8.getEmptySlot() >= 0) {
                  this.state = 2;
                  this.stateTicks = 0;
                  this.waitSubTicks = 0;
                  return true;
               } else {
                  this.closeAhAndCooldown(var2);
                  return true;
               }
            }
         } else if (this.state == 4) {
            if (this.stateTicks > 10) {
               this.state = 0;
               this.idleCheckTimer = 40;
            }

            return true;
         } else if (this.state == 5) {
            if (this.stateTicks <= 2 && var2.getVelocity().horizontalLengthSquared() > 1.0E-4) {
               if (++this.waitSubTicks > 100) {
                  this.state = 0;
                  return false;
               } else {
                  this.stateTicks = 0;
                  return true;
               }
            } else {
               if (this.stateTicks == 2) {
                  if (var8.getStack(this.refillSrcSlot).isEmpty() || var1.currentScreen != null || var2.currentScreenHandler != var2.playerScreenHandler) {
                     this.state = 0;
                     return false;
                  }

                  var1.interactionManager.clickSlot(var2.playerScreenHandler.syncId, this.refillSrcSlot, this.refillHotbarSlot, SlotActionType.SWAP, var2);
                  String var55 = this.refillItemName;
                  int var31 = this.refillHotbarSlot + 1;
                  String var32 = var55;
                  var7.logEvent("refill", var32 + " to hotbar slot " + var31, -3133673470092109671L);
               }

               if (this.stateTicks == 4) {
                  var2.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(var2.playerScreenHandler.syncId));
               }

               if (this.stateTicks > 12) {
                  this.state = 0;
                  this.idleCheckTimer = 40;
               }

               return true;
            }
         } else if (this.state != 10) {
            if (this.state == 12) {
               int var36 = findHotbarItem(var8, Items.EXPERIENCE_BOTTLE);
               if (var36 >= 0 && !findMendableGear(var2, 0.9).isEmpty() && this.xpBottlesThrown < 128) {
                  var8.setSelectedSlot(var36);
                  boolean var40 = TunnelFlyModule.lookAtSlowly(var2, var2.getYaw(), 90.0F, 4.0F);
                  if (var40 && this.stateTicks % 4 == 0 && this.stateTicks > 2) {
                     var1.interactionManager.interactItem(var2, Hand.MAIN_HAND);
                     this.xpBottlesThrown++;
                  }

                  return true;
               } else {
                  this.state = 13;
                  this.stateTicks = 0;
                  return true;
               }
            } else if (this.state == 13) {
               if (this.stateTicks < 20) {
                  return true;
               } else if (this.offhandMendPickSlot >= 0) {
                  if (this.stateTicks == 20) {
                     var8.setSelectedSlot(this.offhandMendPickSlot);
                  }

                  if (this.stateTicks == 22) {
                     var2.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
                     this.offhandMendPickSlot = -1;
                  }

                  return true;
               } else if (this.stateTicks < 26) {
                  return true;
               } else {
                  ItemStack var35 = findMendableGear(var2, 0.9);
                  String var10002;
                  if (var35.isEmpty()) {
                     int var34 = this.xpBottlesThrown;
                     var10002 = "done, " + var34 + " bottles";
                  } else {
                     var10002 = String.format(
                        Locale.ROOT,
                        "%.0f%% after %d bottles (out of them, or %d is the most a go)",
                        getDurabilityRatio(var35) * 100.0,
                        this.xpBottlesThrown,
                        128
                     );
                  }

                  var7.logEvent("mended", var10002, -3133673470092109671L);
                  if (this.savedSlotBeforeMend >= 0) {
                     var8.setSelectedSlot(this.savedSlotBeforeMend);
                  }

                  this.savedSlotBeforeMend = -1;
                  this.state = 0;
                  this.idleCheckTimer = 40;
                  return true;
               }
            } else {
               this.state = 0;
               return false;
            }
         } else {
            int var9 = -1;

            for (int var10 = 0; var10 < PlayerInventory.getHotbarSize() && var9 < 0; var10++) {
               ItemStack var11 = var8.getStack(var10);
               if (isPickaxe(var11) && getDurabilityRatio(var11) < 0.9 && hasMending(var2, var11)) {
                  var9 = var10;
               }
            }

            if (var9 < 0) {
               this.state = 12;
               this.stateTicks = 0;
               return true;
            } else {
               if (this.stateTicks == 1) {
                  var8.setSelectedSlot(var9);
               }

               if (this.stateTicks == 3) {
                  var2.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
                  this.offhandMendPickSlot = var9;
                  int var33 = var9 + 1;
                  var7.logEvent("mend-offhand", "pickaxe from hotbar slot " + var33 + " into the offhand", -3133673470092109671L);
               }

               if (this.stateTicks >= 6) {
                  this.state = 12;
                  this.stateTicks = 0;
               }

               return true;
            }
         }
      }
   }

   static boolean matchesItemIdOrTagList(ItemStack var0, List<String> var1) {
      if (var0.isEmpty()) {
         return false;
      } else {
         Identifier var2 = Registries.ITEM.getId(var0.getItem());
         String var3 = var2.toString();
         String var4 = var2.getPath();

         for (String var6 : var1) {
            String var7 = var6.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
            if (!var7.isEmpty()) {
               if (!var7.startsWith("#")) {
                  if (var7.equals(var3) || var7.equals(var4)) {
                     return true;
                  }
               } else {
                  Identifier var8 = Identifier.tryParse(var7.substring(1));
                  if (var8 != null && var0.isIn(TagKey.of(RegistryKeys.ITEM, var8))) {
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

   private static boolean isSellableStack(ItemStack var0, Predicate var1) {
      return (!var0.isEmpty() && var1.test(var0) && !var0.contains(DataComponentTypes.CUSTOM_NAME) && !var0.hasEnchantments());
   }

   private static int findBestKeepBlockSlot(PlayerInventory var0, Predicate var1) {
      int var2 = -1;
      int var3 = 0;

      for (int var4 = 0; var4 < 36; var4++) {
         ItemStack var5 = var0.getStack(var4);
         if (!var5.isEmpty() && var1.test(var5)) {
            int var6 = var5.getCount() * 2 + (var4 < PlayerInventory.getHotbarSize() ? 1 : 0);
            if (var6 > var3) {
               var3 = var6;
               var2 = var4;
            }
         }
      }

      return var2;
   }

   private static List findSellableSlots(PlayerInventory var0, Predicate var1, Predicate var2) {
      ArrayList var3 = new ArrayList();
      int var4 = findBestKeepBlockSlot(var0, var1);

      for (int var5 = 0; var5 < 36; var5++) {
         if (var5 != var4 && isSellableStack(var0.getStack(var5), var2)) {
            var3.add(var5);
         }
      }

      return var3;
   }

   private static boolean isSellScreenOpen(MinecraftClient var0, ClientPlayerEntity var1) {
      return (var1.currentScreenHandler != var1.playerScreenHandler
            && var1.currentScreenHandler.slots.size() >= 90
            && var0.currentScreen instanceof HandledScreen var2
            && var2.getTitle().getString().toLowerCase(Locale.ROOT).contains("sell"));
   }

   private boolean tickSellState(MinecraftClient var1, ClientPlayerEntity var2, Predicate var3, Predicate var4, InventoryEventSink var5) {
      this.stateTicks++;
      PlayerInventory var6 = var2.getInventory();
      if (this.state == 20) {
         if (this.stateTicks <= 2 && var2.getVelocity().horizontalLengthSquared() > 1.0E-4) {
            if (++this.waitSubTicks > 100) {
               this.state = 0;
               this.pendingBuyCategory = null;
               return false;
            } else {
               this.stateTicks = 0;
               return true;
            }
         } else {
            if (this.stateTicks == 2) {
               this.serverChatQueue.clear();
               var2.networkHandler.sendChatCommand("sell");
               String var22;
               if (this.pendingBuyCategory == null) {
                  var22 = "the inventory is full";
               } else {
                  String var12 = this.pendingBuyCategory.displayName;
                  var22 = "no room for " + var12;
               }

               int var13 = findSellableSlots(var6, var3, var4).size();
               String var14 = var22;
               var5.logEvent("sell", "/sell: " + var14 + "; " + var13 + " stacks on the Sell List", -3133673470092109671L);
            }

            if (this.stateTicks <= 2) {
               return true;
            } else if (isSellScreenOpen(var1, var2)) {
               this.state = 21;
               this.stateTicks = this.soldStacksCount = 0;
               this.soldSlotIndices.clear();
               return true;
            } else {
               if (this.stateTicks > 60) {
                  this.failSell(var2, var5, "the Sell screen never opened");
               }

               return true;
            }
         }
      } else if (this.state == 21) {
         if (!isSellScreenOpen(var1, var2)) {
            this.failSell(var2, var5, "the Sell screen went away");
            return true;
         } else if (this.stateTicks >= 4 && this.stateTicks % 2 == 0) {
            ScreenHandler var21 = var2.currentScreenHandler;
            int var8 = findBestKeepBlockSlot(var6, var3);

            for (int var9 = 0; var9 < var21.slots.size(); var9++) {
               Slot var10 = var21.getSlot(var9);
               if (var10.inventory == var6) {
                  int var11 = var10.getIndex();
                  if (var11 < 36 && var11 != var8 && !this.soldSlotIndices.contains(var11) && isSellableStack(var10.getStack(), var4)) {
                     this.soldSlotIndices.add(var11);
                     var1.interactionManager.clickSlot(var21.syncId, var9, 0, SlotActionType.QUICK_MOVE, var2);
                     this.soldStacksCount++;
                     return true;
                  }
               }
            }

            var2.closeHandledScreen();
            this.state = 22;
            this.stateTicks = 0;
            this.sellChatResult = null;
            return true;
         } else {
            return true;
         }
      } else {
         String var7;
         while ((var7 = (String)this.serverChatQueue.poll()) != null) {
            if (var7.contains("$")) {
               this.sellChatResult = var7.trim();
            }
         }

         if (this.stateTicks >= 6 && (this.sellChatResult != null || this.stateTicks >= 40)) {
            int var10002 = this.soldStacksCount;
            String var10003;
            if (this.sellChatResult != null) {
               String var15 = this.sellChatResult;
               var10003 = "the server said: " + var15;
            } else {
               var10003 = "the server said nothing";
            }

            int var16 = var6.getEmptySlot() >= 0 ? 1 : 0;
            String var17 = var10003;
            int var18 = var10002;
            var5.logEvent("sold", var18 + " stacks; " + var17 + "; room now: " + var16, -3133673470092109671L);
            if (this.pendingBuyCategory == null) {
               if (var6.getEmptySlot() < 0) {
                  var5.logEvent("full", "still full after /sell", -3133673470092109671L);
                  var5.notifyUser("Still full after /sell. Trying again in five minutes.", true, -9023677984839489946L);
                  this.sellCooldownUntilTick = this.tickCounter + 6000;
               }

               this.state = 4;
               this.stateTicks = 0;
               return true;
            } else if (var6.getEmptySlot() < 0) {
               String var19 = this.pendingBuyCategory.displayName;
               var5.logEvent("full", "still no room for " + var19 + " after /sell", -3133673470092109671L);
               String var20 = this.pendingBuyCategory.displayName;
               var5.notifyUser("Still no room for " + var20 + " after /sell. Trying again in five minutes.", true, -9023677984839489946L);
               this.categoryCooldownUntilTick[this.pendingBuyCategory.ordinal()] = this.tickCounter + 6000;
               this.pendingBuyCategory = null;
               this.state = 4;
               this.stateTicks = 0;
               return true;
            } else {
               this.state = 1;
               this.stateTicks = this.waitSubTicks = 0;
               this.lastClickedAhSlot = -1;
               return true;
            }
         } else {
            return true;
         }
      }
   }

   private void failSell(ClientPlayerEntity var1, InventoryEventSink var2, String var3) {
      if (this.pendingBuyCategory == null) {
         var2.logEvent("sell-failed", var3 + "; no /sell for five minutes", -3133673470092109671L);
         var2.notifyUser("/sell did NOT work: " + var3 + ". Trying again in five minutes.", true, -9023677984839489946L);
         this.sellCooldownUntilTick = this.tickCounter + 6000;
         if (var1.currentScreenHandler != var1.playerScreenHandler) {
            var1.closeHandledScreen();
         }

         this.state = 4;
         this.stateTicks = 0;
      } else {
         String var6 = this.pendingBuyCategory.displayName;
         var2.logEvent("sell-failed", var3 + "; no /sell or buy of " + var6 + " for five minutes", -3133673470092109671L);
         String var8 = this.pendingBuyCategory.displayName;
         var2.notifyUser("/sell did NOT work: " + var3 + ". Not buying " + var8 + " for five minutes.", true, -9023677984839489946L);
         this.categoryCooldownUntilTick[this.pendingBuyCategory.ordinal()] = this.tickCounter + 6000;
         this.pendingBuyCategory = null;
         if (var1.currentScreenHandler != var1.playerScreenHandler) {
            var1.closeHandledScreen();
         }

         this.state = 4;
         this.stateTicks = 0;
      }
   }

   private static boolean isAuctionScreenOpen(MinecraftClient var0, ClientPlayerEntity var1) {
      return (var1.currentScreenHandler != var1.playerScreenHandler
            && var1.currentScreenHandler.slots.size() >= 90
            && var0.currentScreen instanceof HandledScreen var2
            && var2.getTitle().getString().contains("Auction"));
   }

   private void closeAhAndCooldown(ClientPlayerEntity var1) {
      if (var1.currentScreenHandler != var1.playerScreenHandler) {
         var1.closeHandledScreen();
      }

      this.state = 4;
      this.stateTicks = 0;
   }

   private void failBuy(ClientPlayerEntity var1, InventoryEventSink var2, String var3) {
      String var5 = this.pendingBuyCategory.displayName;
      var2.logEvent("buy-failed", var5 + ": " + var3 + "; not tried again for five minutes", -3133673470092109671L);
      String var7 = this.pendingBuyCategory.displayName;
      var2.notifyUser("Could NOT buy " + var7 + ": " + var3 + ". Trying again in five minutes.", true, -9023677984839489946L);
      this.categoryCooldownUntilTick[this.pendingBuyCategory.ordinal()] = this.tickCounter + 6000;
      this.closeAhAndCooldown(var1);
   }

   private static boolean isDispensableHotbarItem(ItemStack var0, Predicate var1) {
      return (!var0.isEmpty()
            && !isPickaxe(var0)
            && !var0.isOf(Items.FIREWORK_ROCKET)
            && !var0.isOf(Items.GOLDEN_CARROT)
            && !var0.isOf(Items.ENDER_PEARL)
            && !var0.isOf(Items.EXPERIENCE_BOTTLE)
            && !var0.isOf(Items.TOTEM_OF_UNDYING)
            && !var0.isOf(Items.ELYTRA)
            && !var0.contains(DataComponentTypes.FOOD)
            && !var1.test(var0));
   }

   private int getItemHotbarGroup(ItemStack var1, Predicate var2) {
      if (var1.isEmpty() || isPickaxe(var1)) {
         return 0;
      } else if (var1.isOf(Items.FIREWORK_ROCKET)) {
         return 1;
      } else if (var1.isOf(Items.GOLDEN_CARROT)) {
         return 2;
      } else if (var1.isOf(Items.ENDER_PEARL)) {
         return 3;
      } else if (var1.isOf(Items.EXPERIENCE_BOTTLE)) {
         return 4;
      } else if (var2.test(var1)) {
         return 5;
      } else {
         return var1.contains(DataComponentTypes.FOOD) ? 6 : 0;
      }
   }

   private boolean tryStartHotbarRefill(MinecraftClient var1, ClientPlayerEntity var2, boolean var3, Predicate<ItemStack> var4, InventoryEventSink var5) {
      PlayerInventory var6 = var2.getInventory();
      int var7 = PlayerInventory.getHotbarSize();
      ArrayList<Predicate<ItemStack>> var8 = new ArrayList<>();
      var8.add(SupplyAndSellManager::isPickaxe);
      if (var3) {
         var8.add(SupplyAndSellManager::isFireworkRocket);
      }

      var8.add(SupplyAndSellManager::isGoldenCarrot);
      var8.add(SupplyAndSellManager::isEnderPearl);
      var8.add(var4);
      if (this.needsMending) {
         var8.add(SupplyAndSellManager::isExperienceBottle);
      }

      for (Predicate<ItemStack> var10 : var8) {
         boolean var11 = false;

         for (int var12 = 0; var12 < var7 && !var11; var12++) {
            var11 = var10.test(var6.getStack(var12));
         }

         int var18 = -1;
         if (var11 && var10 == var4) {
            int var13 = 0;
            int var14 = 0;

            for (int var15 = 0; var15 < var7; var15++) {
               ItemStack var16 = var6.getStack(var15);
               if (var4.test(var16) && var16.getCount() > var13) {
                  var13 = var16.getCount();
                  var18 = var15;
               }
            }

            for (int var22 = var7; var22 < 36; var22++) {
               if (var4.test(var6.getStack(var22))) {
                  var14 = Math.max(var14, var6.getStack(var22).getCount());
               }
            }

            var11 = !(var13 < 32 && var14 > var13);
         }

         if (!var11) {
            int var19 = -1;

            for (int var20 = var7; var20 < 36; var20++) {
               if (var10.test(var6.getStack(var20))) {
                  if (var19 < 0 || var10 == var4 && var6.getStack(var20).getCount() > var6.getStack(var19).getCount()) {
                     var19 = var20;
                  }

                  if (var10 != var4) {
                     break;
                  }
               }
            }

            if (var19 >= 0) {
               int var21 = var18;

               for (int var23 = 0; var23 < var7 && var21 < 0; var23++) {
                  if (var6.getStack(var23).isEmpty()) {
                     var21 = var23;
                  }
               }

               for (int var24 = var7 - 1; var24 >= 0 && var21 < 0; var24--) {
                  if (isDispensableHotbarItem(var6.getStack(var24), var4)) {
                     var21 = var24;
                  }
               }

               for (int var25 = var7 - 1; var25 >= 0 && var21 < 0; var25--) {
                  if (var6.getStack(var25).isOf(Items.TOTEM_OF_UNDYING)) {
                     var21 = var25;
                  }
               }

               for (int var26 = var7 - 1; var26 >= 0 && var21 < 0 && !this.needsMending; var26--) {
                  if (var6.getStack(var26).isOf(Items.EXPERIENCE_BOTTLE)) {
                     var21 = var26;
                  }
               }

               for (int var27 = var7 - 1; var27 >= 1 && var21 < 0; var27--) {
                  int var28 = this.getItemHotbarGroup(var6.getStack(var27), var4);

                  for (int var17 = 0; var17 < var27 && var28 != 0 && var21 < 0; var17++) {
                     if (this.getItemHotbarGroup(var6.getStack(var17), var4) == var28) {
                        var21 = var27;
                     }
                  }
               }

               if (var21 < 0) {
                  return false;
               }

               this.refillSrcSlot = var19;
               this.refillHotbarSlot = var21;
               this.refillItemName = var6.getStack(var19).getName().getString();
               this.state = 5;
               this.stateTicks = this.waitSubTicks = 0;
               return true;
            }

            if (var10 == var4 && !this.warnedNoBlocks) {
               this.warnedNoBlocks = true;
               var5.logEvent("no-blocks", "no deepslate, stone, cobble, tuff or the like on it: it can't bridge or pillar up", -3133673470092109671L);
               var5.notifyUser(
                  "No blocks on you to place (deepslate, stone, cobblestone, tuff...). It can't bridge or pillar up until it has some.",
                  true,
                  -9023677984839489946L
               );
            }
         }
      }

      return false;
   }

   private static boolean isExperienceBottle(ItemStack var0) {
      return var0.isOf(Items.EXPERIENCE_BOTTLE);
   }

   private static boolean isEnderPearl(ItemStack var0) {
      return var0.isOf(Items.ENDER_PEARL);
   }

   private static boolean isGoldenCarrot(ItemStack var0) {
      return var0.isOf(Items.GOLDEN_CARROT);
   }

   private static boolean isFireworkRocket(ItemStack var0) {
      return var0.isOf(Items.FIREWORK_ROCKET);
   }

   private static final double MEND_START_THRESHOLD = 0.25;
   private static final double MEND_STOP_THRESHOLD = 0.9;
}
