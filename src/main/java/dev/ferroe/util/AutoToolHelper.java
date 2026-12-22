package dev.ferroe.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Best-hotbar tool selection while mining. */
public final class AutoToolHelper {
   /** Skip nearly-dead tools when a healthier one exists. */
   private static final float MIN_DURABILITY = 0.05F;

   private static int savedSlot = -1;
   private static boolean wasMining;

   private AutoToolHelper() {
   }

   public static void reset() {
      savedSlot = -1;
      wasMining = false;
   }

   public static void tick(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null || mc.screen != null) {
         reset();
         return;
      }

      boolean mining = mc.options != null && mc.options.keyAttack.isDown();
      if (!mining) {
         if (wasMining) {
            restoreSaved(player);
         }
         wasMining = false;
         return;
      }

      if (!wasMining) {
         savedSlot = player.getInventory().getSelectedSlot();
      }
      wasMining = true;

      if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) {
         return;
      }

      BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
      BlockState state = mc.level.getBlockState(pos);
      if (state.isAir()) {
         return;
      }

      int best = findBestHotbarSlot(player, state);
      if (best < 0) {
         return;
      }

      int current = player.getInventory().getSelectedSlot();
      if (best == current) {
         return;
      }

      float currentSpeed = destroySpeed(player.getMainHandItem(), state);
      float bestSpeed = destroySpeed(player.getInventory().getItem(best), state);
      if (bestSpeed <= currentSpeed + 0.05F) {
         return;
      }

      InventoryHelper.selectHotbarSlot(best);
   }

   private static void restoreSaved(LocalPlayer player) {
      if (savedSlot < 0) {
         return;
      }
      if (player.getInventory().getSelectedSlot() != savedSlot) {
         InventoryHelper.selectHotbarSlot(savedSlot);
      }
      savedSlot = -1;
   }

   /**
    * Prefer the fastest tool that still has reasonable durability. If every
    * candidate is nearly broken, use whichever has the most durability left.
    */
   public static int findBestHotbarSlot(LocalPlayer player, BlockState state) {
      int bestSpeed = -1;
      float bestSpeedValue = -1.0F;
      int bestDurability = -1;
      float bestDurabilityRatio = -1.0F;

      for (int i = 0; i < 9; ++i) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.isEmpty()) {
            continue;
         }
         float speed = destroySpeed(stack, state);
         if (speed <= 1.0F) {
            continue;
         }
         float ratio = durabilityRatio(stack);

         if (ratio >= MIN_DURABILITY && speed > bestSpeedValue) {
            bestSpeedValue = speed;
            bestSpeed = i;
         }

         if (ratio > bestDurabilityRatio) {
            bestDurabilityRatio = ratio;
            bestDurability = i;
         }
      }

      if (bestSpeed >= 0) {
         return bestSpeed;
      }
      return bestDurability;
   }

   private static float destroySpeed(ItemStack stack, BlockState state) {
      if (stack.isEmpty()) {
         return 1.0F;
      }
      return stack.getDestroySpeed(state);
   }

   private static float durabilityRatio(ItemStack stack) {
      if (!stack.isDamageableItem()) {
         return 1.0F;
      }
      int max = stack.getMaxDamage();
      if (max <= 0) {
         return 1.0F;
      }
      return (max - stack.getDamageValue()) / (float) max;
   }
}
