package com.petey.addon.modules;

import com.petey.addon.PeteyAddon;
import com.petey.addon.mixin.MultiPlayerGameModeAccessor;
import com.petey.core.chat.ModuleChat;
import com.petey.core.event.EventHandler;
import com.petey.core.event.impl.TickEvent;
import com.petey.core.module.ClientModule;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.ModeSetting;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class SpawnerExtractorModule extends ClientModule {
   private static SpawnerExtractorModule instance;
   private static final Set playerPlacedEnderChests = ConcurrentHashMap.newKeySet();
   private final ModeSetting modeSetting = (ModeSetting)this.addSetting(
      "mode", new ModeSetting("Mines", "Hold Left Click", new String[]{"Hold Left Click", "On"})
   );
   private final BooleanSetting enderChestsSetting = (BooleanSetting)this.addSetting("ender-chests", new BooleanSetting("Ender Chests Not Yours", false));
   private final Map cooldownUntilTickByPos = new HashMap();
   private final Set hitPlayerUuids = new HashSet();
   private PlayerEntity pendingCombatTarget;
   private BlockPos targetBlockPos;
   private BlockPos breakingBlockPos;
   private boolean needsSneak;
   private boolean sneakHeld;
   private boolean warnedNoSilkPick;
   private boolean combatAimedThisTick;
   private int aimedAtBlock;
   private int itemCountBeforeBreak;
   private int noDropStreak;
   private int breakCancelRetries;
   private long lastBreakTick = -100L;
   private long lastBreakCompleteTick = -1L;

   public SpawnerExtractorModule() {
      super(
         "peteys-spawner-extractor",
         "Petey's Spawner Extractor",
         "Mines every spawner in reach through the blocks in front, from as far as the server takes it, with your best Silk Touch pickaxe; crouches when that brings one in reach and keeps going when a stacked spawner comes back. Hits each player who comes close once, to put them in combat. Mines: On, or only while you hold left click. Optionally Ender Chests you didn't place. Made by Petey.",
         PeteyAddon.CATEGORY
      );
      instance = this;
   }

   public static void markPlacedEnderChest(BlockPos var0) {
      playerPlacedEnderChests.add(var0.asLong());
   }

   public static boolean isActivelyMining() {
      SpawnerExtractorModule var0 = instance;
      return (var0 != null && var0.isEnabled() && var0.targetBlockPos != null);
   }

   protected void onEnable() {
      this.hitPlayerUuids.clear();
      this.pendingCombatTarget = null;
   }

   protected void onDisable() {
      this.resetMiningState(MinecraftClient.getInstance());
   }

   @EventHandler
   public void onTick(TickEvent var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      ClientPlayerEntity var3 = var2.player;
      if (var3 == null || var2.world == null || var2.interactionManager == null || var2.currentScreen != null) {
         this.resetMiningState(var2);
      } else if (this.modeSetting.is("Hold Left Click") && !var2.options.attackKey.isPressed()) {
         this.resetMiningState(var2);
      } else {
         if (this.targetBlockPos != null && this.lastBreakCompleteTick < 0L && !this.isTargetBlock(var2, this.targetBlockPos)) {
            this.resetMiningState(var2);
         }

         if (this.targetBlockPos == null) {
            this.targetBlockPos = this.findNearestTarget(var2);
            this.aimedAtBlock = 0;
            this.breakCancelRetries = 0;
            this.noDropStreak = 0;
            if (this.targetBlockPos == null) {
               return;
            }
         }

         if (!selectSilkTouchPickaxe(var3)) {
            if (!this.warnedNoSilkPick) {
               ModuleChat.send(this, ModuleChat.body().danger("No Silk Touch pickaxe in your hotbar."));
            }

            this.warnedNoSilkPick = true;
            this.resetMiningState(var2);
         } else {
            this.warnedNoSilkPick = false;
            this.setSneakHeld(var2, this.needsSneak);
            if (!this.needsSneak || var3.isInSneakingPose()) {
               if (!this.tickCombatTag(var2, var3)) {
                  lookAtBlock(var3, this.targetBlockPos);
                  long var4 = var2.world.getTime();
                  BlockState var6 = var2.world.getBlockState(this.targetBlockPos);
                  if (this.aimedAtBlock == 0) {
                     this.aimedAtBlock = 1;
                  } else {
                     MultiPlayerGameModeAccessor var7 = (MultiPlayerGameModeAccessor)var2.interactionManager;
                     Direction var8 = getClosestFace(var3.getEyePos(), this.targetBlockPos);
                     if (var6.isAir()) {
                        if (this.lastBreakCompleteTick >= 0L && var4 - this.lastBreakCompleteTick > 6L) {
                           this.targetBlockPos = null;
                           this.lastBreakCompleteTick = -1L;
                        }
                     } else {
                        if (this.lastBreakCompleteTick >= 0L) {
                           int var9 = countInventoryItem(var3, var6) - this.itemCountBeforeBreak;
                           this.noDropStreak = var9 > 0 ? 0 : this.noDropStreak + 1;
                           if (var9 > 0) {
                              this.breakCancelRetries = 0;
                           }

                           this.lastBreakCompleteTick = -1L;
                           var7.petey$setDestroyDelay(0);
                           if (this.noDropStreak >= 3) {
                              this.breakCancelRetries++;
                              if (this.breakCancelRetries > 2) {
                                 this.cooldownUntilTickByPos.put(this.targetBlockPos.asLong(), var4 + 200L);
                                 this.resetMiningState(var2);
                                 return;
                              }

                              var2.interactionManager.cancelBlockBreaking();
                              this.noDropStreak = 0;
                              this.breakingBlockPos = null;
                           }
                        }

                        if (!this.targetBlockPos.equals(this.breakingBlockPos)) {
                           if (var4 - this.lastBreakTick < 6L) {
                              return;
                           }

                           var7.petey$setDestroyDelay(0);
                           var2.interactionManager.attackBlock(this.targetBlockPos, var8);
                           this.breakingBlockPos = this.targetBlockPos;
                        }

                        float var10 = var7.petey$getDestroyProgress();
                        if (var10 + var6.calcBlockBreakingDelta(var3, var2.world, this.targetBlockPos) >= 1.0F && var4 - this.lastBreakTick < 8L) {
                           var3.swingHand(Hand.MAIN_HAND);
                        } else {
                           var2.interactionManager.updateBlockBreakingProgress(this.targetBlockPos, var8);
                           var3.swingHand(Hand.MAIN_HAND);
                           if (var10 > 0.0F && var7.petey$getDestroyProgress() == 0.0F) {
                              this.lastBreakTick = this.lastBreakCompleteTick = var4;
                              this.itemCountBeforeBreak = countInventoryItem(var3, var6);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean tickCombatTag(MinecraftClient var1, ClientPlayerEntity var2) {
      if (this.pendingCombatTarget != null
         && (this.pendingCombatTarget.isRemoved() || !this.pendingCombatTarget.isAlive() || !isPlayerInAttackRange(var2, this.pendingCombatTarget))) {
         this.pendingCombatTarget = null;
      }

      if (this.pendingCombatTarget == null) {
         double var3 = Double.MAX_VALUE;

         for (PlayerEntity var6 : var1.world.getPlayers()) {
            if (var6 != var2 && !var6.isSpectator() && !var6.isCreative() && var6.isAlive() && !this.hitPlayerUuids.contains(var6.getUuid()) && isPlayerInAttackRange(var2, var6)
               )
             {
               double var7 = var6.getBoundingBox().squaredMagnitude(var2.getEyePos());
               if (var7 < var3) {
                  var3 = var7;
                  this.pendingCombatTarget = var6;
               }
            }
         }

         this.combatAimedThisTick = false;
         if (this.pendingCombatTarget == null) {
            return false;
         }
      }

      Vec3d var9 = var2.getEyePos();
      Box var4 = this.pendingCombatTarget.getBoundingBox();
      Vec3d var10 = new Vec3d(
         MathHelper.clamp(var9.x, var4.minX + 0.05, var4.maxX - 0.05),
         MathHelper.clamp(var9.y, var4.minY + 0.1, var4.maxY - 0.1),
         MathHelper.clamp(var9.z, var4.minZ + 0.05, var4.maxZ - 0.05)
      );
      var2.setYaw(BlockRay.yawTo(var9, var10));
      var2.setPitch(BlockRay.pitchTo(var9, var10));
      if (!this.combatAimedThisTick) {
         this.combatAimedThisTick = true;
         return true;
      } else {
         var1.interactionManager.attackEntity(var2, this.pendingCombatTarget);
         var2.swingHand(Hand.MAIN_HAND);
         this.hitPlayerUuids.add(this.pendingCombatTarget.getUuid());
         this.pendingCombatTarget = null;
         this.combatAimedThisTick = false;
         this.aimedAtBlock = 0;
         return true;
      }
   }

   private static boolean isPlayerInAttackRange(ClientPlayerEntity var0, PlayerEntity var1) {
      double var2 = var0.getEntityInteractionRange() - 0.05;
      return (var1.getBoundingBox().squaredMagnitude(var0.getEyePos()) <= var2 * var2);
   }

   private static int countInventoryItem(ClientPlayerEntity var0, BlockState var1) {
      Item var2 = var1.getBlock().asItem();
      int var3 = 0;
      PlayerInventory var4 = var0.getInventory();

      for (int var5 = 0; var5 < var4.size(); var5++) {
         ItemStack var6 = var4.getStack(var5);
         if (var6.isOf(var2)) {
            var3 += var6.getCount();
         }
      }

      return var3;
   }

   private BlockPos findNearestTarget(MinecraftClient var1) {
      ClientPlayerEntity var2 = var1.player;
      Vec3d var3 = var2.getEntityPos();
      BlockPos var4 = null;
      double var5 = 99.0;
      boolean var7 = false;
      BlockPos var8 = var2.getBlockPos();
      long var9 = var1.world.getTime();
      this.cooldownUntilTickByPos.values().removeIf(t -> isCooldownExpired(var9, (Long)t));

      for (BlockPos var12 : BlockPos.iterate(var8.add(-6, -6, -6), var8.add(6, 7, 6))) {
         if (this.isTargetBlock(var1, var12) && !this.cooldownUntilTickByPos.containsKey(var12.asLong())) {
            Box var13 = new Box(var12);
            double var14 = Math.sqrt(var13.squaredMagnitude(var3.add(0.0, 1.62, 0.0)));
            double var16 = Math.sqrt(var13.squaredMagnitude(var3.add(0.0, 1.27, 0.0)));
            double var18 = Math.min(var14, var16);
            if (!(var18 > 5.380000000000001) && !(var18 >= var5)) {
               var5 = var18;
               var4 = var12.toImmutable();
               var7 = var16 + 0.001 < var14 && var14 > 5.380000000000001;
            }
         }
      }

      this.needsSneak = var7;
      return var4;
   }

   private boolean isTargetBlock(MinecraftClient var1, BlockPos var2) {
      BlockState var3 = var1.world.getBlockState(var2);
      if (var3.isOf(Blocks.SPAWNER)) {
         return true;
      } else {
         return (this.enderChestsSetting.get() && var3.isOf(Blocks.ENDER_CHEST) && !playerPlacedEnderChests.contains(var2.asLong()));
      }
   }

   private static void lookAtBlock(ClientPlayerEntity var0, BlockPos var1) {
      Vec3d var2 = var0.getEyePos();
      Vec3d var3 = new Vec3d(
         MathHelper.clamp(var2.x, var1.getX() + 0.02, var1.getX() + 0.98),
         MathHelper.clamp(var2.y, var1.getY() + 0.02, var1.getY() + 0.98),
         MathHelper.clamp(var2.z, var1.getZ() + 0.02, var1.getZ() + 0.98)
      );
      var0.setYaw(BlockRay.yawTo(var2, var3));
      var0.setPitch(BlockRay.pitchTo(var2, var3));
   }

   private static Direction getClosestFace(Vec3d var0, BlockPos var1) {
      Vec3d var2 = var0.subtract(Vec3d.ofCenter(var1));
      return Direction.getFacing(var2.x, var2.y, var2.z);
   }

   private static boolean selectSilkTouchPickaxe(ClientPlayerEntity var0) {
      PlayerInventory var1 = var0.getInventory();
      Optional var2 = var0.getEntityWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.SILK_TOUCH);
      if (var2.isEmpty()) {
         return false;
      } else {
         int var3 = -1;
         float var4 = 0.0F;
         BlockState var5 = Blocks.SPAWNER.getDefaultState();

         for (int var6 = 0; var6 < 9; var6++) {
            ItemStack var7 = var1.getStack(var6);
            if (!var7.isEmpty() && var7.isIn(ItemTags.PICKAXES) && EnchantmentHelper.getLevel((RegistryEntry)var2.get(), var7) > 0) {
               float var8 = var7.getMiningSpeedMultiplier(var5) + hasSilkTouch(var0, var7) * 0.01F;
               if (var8 > var4) {
                  var4 = var8;
                  var3 = var6;
               }
            }
         }

         if (var3 < 0) {
            return false;
         } else {
            if (var1.getSelectedSlot() != var3) {
               var1.setSelectedSlot(var3);
            }

            return true;
         }
      }
   }

   private static int hasSilkTouch(ClientPlayerEntity var0, ItemStack var1) {
      Optional var2 = var0.getEntityWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.EFFICIENCY);
      return var2.isPresent() ? EnchantmentHelper.getLevel((RegistryEntry)var2.get(), var1) : 0;
   }

   private void resetMiningState(MinecraftClient var1) {
      if (this.targetBlockPos != null && var1.interactionManager != null && var1.interactionManager.isBreakingBlock()) {
         var1.interactionManager.cancelBlockBreaking();
      }

      this.targetBlockPos = null;
      this.breakingBlockPos = null;
      this.lastBreakCompleteTick = -1L;
      this.noDropStreak = 0;
      this.pendingCombatTarget = null;
      this.combatAimedThisTick = false;
      if (this.sneakHeld) {
         this.setSneakHeld(var1, false);
      }
   }

   private void setSneakHeld(MinecraftClient var1, boolean var2) {
      if (var2 != this.sneakHeld) {
         KeyBinding var3 = var1.options.sneakKey;
         if ((Boolean)var1.options.getSneakToggled().getValue()) {
            var3.setPressed(true);
         } else {
            var3.setPressed(var2);
         }

         this.sneakHeld = var2;
      }
   }

   private static boolean isCooldownExpired(long var0, Long var2) {
      return (var2 < var0);
   }

   private static final double MAX_REACH = 5.4;
   private static final double STANDING_EYE_HEIGHT = 1.62;
   private static final double SNEAKING_EYE_HEIGHT = 1.27;
}
