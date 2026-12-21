package dev.ferroe.module.modules.donut.dig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;

/** Pickaxe selection and legit-style block breaking (hold attack + look at block). */
public final class BaseFinderMining {
   private static BlockPos activeTarget;

   private BaseFinderMining() {
   }

   /** Hotbar must contain a pickaxe; slot selection is left to Auto Tool. */
   public static boolean hasPickaxeInHotbar(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player == null) {
         return false;
      }
      for (int i = 0; i < 9; ++i) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.is(Items.DIAMOND_PICKAXE) || stack.is(Items.NETHERITE_PICKAXE)
               || stack.is(Items.IRON_PICKAXE) || stack.is(Items.GOLDEN_PICKAXE)
               || stack.is(Items.STONE_PICKAXE) || stack.is(Items.WOODEN_PICKAXE)) {
            return true;
         }
      }
      return false;
   }

   /**
    * Aim at {@code pos} and hold attack until the block breaks.
    * <p>
    * Aiming and holding the attack key is all this does. It deliberately does
    * <em>not</em> call {@code startDestroyBlock} / {@code continueDestroyBlock}
    * itself: vanilla already advances block damage once per tick for whatever
    * the crosshair is on while attack is held, so driving it manually as well
    * ticked the same block twice a tick. That breaks blocks at double the legal
    * speed, which servers reject outright — the block never actually breaks and
    * mining appears stuck. Letting vanilla own the break loop keeps the timing
    * and the packet order identical to a player holding left click.
    */
   public static boolean mineBlock(Minecraft mc, BlockPos pos, float rotSpeed) {
      LocalPlayer player = mc.player;
      ClientLevel level = mc.level;
      if (player == null || level == null || mc.gameMode == null || pos == null) {
         return false;
      }
      BlockState state = level.getBlockState(pos);
      if (state.isAir() || !isMineable(state)) {
         if (pos.equals(activeTarget)) {
            stopMining(mc);
         }
         return false;
      }

      aimAtBlock(player, pos, rotSpeed);
      activeTarget = pos.immutable();
      mc.options.keyAttack.setDown(true);
      return true;
   }

   public static void stopMining(Minecraft mc) {
      activeTarget = null;
      BaseFinderMovement.stopAttack(mc);
   }

   /** Hold attack without changing look — used when bore angle is already set. */
   public static void holdAttack(Minecraft mc) {
      if (mc != null && mc.options != null) {
         mc.options.keyAttack.setDown(true);
      }
   }

   public static boolean isBedrock(ClientLevel level, BlockPos pos) {
      return level != null && pos != null && level.getBlockState(pos).is(Blocks.BEDROCK);
   }

   public static boolean isDanger(BlockState state) {
      if (state == null || state.isAir()) {
         return false;
      }
      Block b = state.getBlock();
      return b == Blocks.LAVA || b == Blocks.WATER || b == Blocks.MAGMA_BLOCK;
   }

   public static boolean isFallingRisk(BlockState state) {
      if (state == null || state.isAir()) {
         return false;
      }
      Block b = state.getBlock();
      return b instanceof FallingBlock || b == Blocks.GRAVEL || b == Blocks.SAND;
   }

   /** Pitch must be this close to 90° before attack is held. */
   public static final float DIG_DOWN_PITCH = 90.0F;
   public static final float DIG_DOWN_PITCH_READY = 2.5F;

   /** Dig straight down toward target Y — look straight down first, then mine. */
   public static boolean digDownStep(Minecraft mc, int targetY, float rotSpeed) {
      LocalPlayer player = mc.player;
      return digDownStep(mc, targetY, rotSpeed, player != null ? player.getYRot() : 0.0F);
   }

   /**
    * @return {@code true} while still digging (or aiming). {@code false} when target Y reached / can't dig.
    */
   public static boolean digDownStep(Minecraft mc, int targetY, float rotSpeed, float holdYaw) {
      LocalPlayer player = mc.player;
      ClientLevel level = mc.level;
      if (player == null || level == null) {
         return false;
      }
      if (!hasPickaxeInHotbar(mc)) {
         return false;
      }
      if (player.getY() <= targetY + 0.35) {
         stopMining(mc);
         return false;
      }

      BlockPos below = player.blockPosition().below();
      if (isBedrock(level, below) || isBedrock(level, below.below())) {
         stopMining(mc);
         return true;
      }

      // Straight down first — never swing until the crosshair is actually looking down.
      BaseFinderRotation.holdLook(player, holdYaw, DIG_DOWN_PITCH, Math.max(rotSpeed, 8.0F));
      if (!isLookingStraightDown(player)) {
         BaseFinderMovement.stopAttack(mc);
         return true;
      }
      holdAttack(mc);
      return true;
   }

   public static boolean isLookingStraightDown(LocalPlayer player) {
      return player != null && player.getXRot() >= DIG_DOWN_PITCH - DIG_DOWN_PITCH_READY;
   }

   private static void aimAtBlock(LocalPlayer player, BlockPos pos, float rotSpeed) {
      Vec3 eye = player.getEyePosition(1.0F);
      Vec3 center = Vec3.atCenterOf(pos);
      Vec3 delta = center.subtract(eye);
      double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
      float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
      float pitch = (float) Math.toDegrees(Math.atan2(-delta.y, horiz));
      pitch = Mth.clamp(pitch, -90.0F, 90.0F);

      if (rotSpeed >= 90.0F) {
         player.setYRot(yaw);
         player.setXRot(pitch);
      } else {
         BaseFinderRotation.smoothToward(player, yaw, pitch, rotSpeed);
      }
   }

   private static Direction bestFace(LocalPlayer player, BlockPos pos) {
      Vec3 eye = player.getEyePosition(1.0F);
      Vec3 center = Vec3.atCenterOf(pos);
      Direction face = Direction.UP;
      double best = Double.MAX_VALUE;
      for (Direction d : Direction.values()) {
         Vec3 hit = center.add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
         double dist = eye.distanceToSqr(hit);
         if (dist < best) {
            best = dist;
            face = d;
         }
      }
      return face;
   }

   private static boolean isMineable(BlockState state) {
      Block b = state.getBlock();
      return b != Blocks.BEDROCK && b != Blocks.BARRIER && !state.isAir();
   }
}
