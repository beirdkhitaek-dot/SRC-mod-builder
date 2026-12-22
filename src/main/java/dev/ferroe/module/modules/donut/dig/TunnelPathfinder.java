package dev.ferroe.module.modules.donut.dig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
/**
 * Straight-line tunnel miner along a locked 8-way heading.
 * <ul>
 *   <li>1×1 — look dead-forward, walk (no crouch), mine the face under the crosshair</li>
 *   <li>2×1 — fixed ~26.5° look-down so feet + head stay under one crosshair</li>
 * </ul>
 * Stops for lava, gravel/sand cascades, infested stone, and open cave pockets.
 */
public final class TunnelPathfinder {
   /**
    * Fixed look-down for 2×1: hits feet + head face under one crosshair while walking.
    * Geometric chase was too steep when close to the wall and kept pitching every tick.
    */
   private static final float PITCH_2X1 = 26.5F;
   private static final float HUMAN_YAW_DRIFT = 1.2F;
   private static final float HUMAN_PITCH_DRIFT = 0.9F;

   private TunnelPathfinder() {
   }

   public enum Step {
      ADVANCE,
      WAIT
   }

   public record Plan(Step step, BaseFinderMovement.Locomotion locomotion, boolean holdMine) {
      public static Plan idle() {
         return new Plan(Step.WAIT, BaseFinderMovement.Locomotion.NONE, false);
      }
   }

   public static Plan plan(Minecraft mc, TunnelHeading heading, TunnelBoreSize size, float rotSpeed) {
      LocalPlayer player = mc.player;
      ClientLevel level = mc.level;
      if (player == null || level == null || heading == null || size == null) {
         return Plan.idle();
      }

      boolean twoHigh = size.twoHigh();
      BlockPos feet = player.blockPosition();
      BlockPos head = feet.above();
      BlockPos front = heading.forwardBlock(feet);
      BlockPos frontHead = front.above();
      BlockPos frontGround = front.below();

      float lookYaw = heading.yaw() + humanDrift(0.37F, HUMAN_YAW_DRIFT);
      float lookPitch = (twoHigh ? PITCH_2X1 : 0.0F) + humanDrift(0.51F, HUMAN_PITCH_DRIFT);
      lookPitch = Mth.clamp(lookPitch, twoHigh ? 20.0F : -4.0F, twoHigh ? 32.0F : 8.0F);

      // Emergency: gravel/sand already in our cell — stop walking, keep digging out.
      if (isFallingSolid(level, feet) || isFallingSolid(level, head)) {
         BaseFinderRotation.holdLook(player, lookYaw, lookPitch, rotSpeed);
         return new Plan(Step.WAIT, BaseFinderMovement.Locomotion.NONE, true);
      }

      if (isLiquidOrMagma(level, front) || (twoHigh && isLiquidOrMagma(level, frontHead))
            || isLiquidOrMagma(level, frontGround)) {
         BaseFinderRotation.holdLook(player, lookYaw, lookPitch, rotSpeed);
         return Plan.idle();
      }

      if (isAvoidMine(level, front) || (twoHigh && isAvoidMine(level, frontHead))) {
         BaseFinderRotation.holdLook(player, lookYaw, lookPitch, rotSpeed);
         return Plan.idle();
      }

      if (hasFallingAbove(level, twoHigh ? frontHead : front, 5)
            || hasFallingAbove(level, head, 4)) {
         BaseFinderRotation.holdLook(player, lookYaw, lookPitch, rotSpeed);
         return Plan.idle();
      }

      if (!groundSafeAhead(level, heading, feet, 3) || openCaveAhead(level, heading, feet, twoHigh)) {
         BaseFinderRotation.holdLook(player, lookYaw, lookPitch, rotSpeed);
         return Plan.idle();
      }

      BaseFinderRotation.holdLook(player, lookYaw, lookPitch, rotSpeed);

      boolean jump = false;
      BlockPos landing = heading.forwardBlock(front).below();
      if (level.getBlockState(frontGround).isAir()
            && !isLiquidOrMagma(level, frontGround.below())
            && !level.getBlockState(landing).isAir()
            && !isLiquidOrMagma(level, landing)) {
         jump = player.onGround();
      }
      if (level.getBlockState(feet.below()).isAir()) {
         jump = true;
      }

      // 1×1 and 2×1 both walk upright — no crouch bore.
      BaseFinderMovement.Locomotion walkLoc =
            new BaseFinderMovement.Locomotion(true, false, false, false, jump, false, false);
      return new Plan(Step.ADVANCE, walkLoc, true);
   }

   private static float humanDrift(float phase, float amplitude) {
      double t = System.nanoTime() * 1.0E-9;
      return (float) (Math.sin(t * (1.15 + phase) + phase * 9.0) * amplitude * 0.55
            + Math.sin(t * (0.37 + phase * 0.2) + 2.1) * amplitude * 0.45);
   }

   private static boolean isLiquidOrMagma(ClientLevel level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.isAir()) {
         return false;
      }
      Block b = state.getBlock();
      return b == Blocks.LAVA || b == Blocks.WATER || b == Blocks.MAGMA_BLOCK;
   }

   private static boolean isFallingSolid(ClientLevel level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.isAir()) {
         return false;
      }
      Block b = state.getBlock();
      return b instanceof FallingBlock || b == Blocks.GRAVEL || b == Blocks.SAND || b == Blocks.RED_SAND;
   }

   private static boolean isInfested(BlockState state) {
      return state != null && state.getBlock() instanceof InfestedBlock;
   }

   private static boolean isAvoidMine(ClientLevel level, BlockPos pos) {
      BlockState state = level.getBlockState(pos);
      if (state.isAir()) {
         return false;
      }
      return isFallingSolid(level, pos) || isInfested(state) || isLiquidOrMagma(level, pos);
   }

   private static boolean hasFallingAbove(ClientLevel level, BlockPos from, int maxUp) {
      for (int y = 1; y <= maxUp; y++) {
         BlockPos above = from.above(y);
         BlockState state = level.getBlockState(above);
         if (state.isAir()) {
            continue;
         }
         if (isFallingSolid(level, above) || isLiquidOrMagma(level, above)) {
            return true;
         }
         if (!(state.getBlock() instanceof FallingBlock) && !isInfested(state)) {
            break;
         }
      }
      return false;
   }

   private static boolean groundSafeAhead(ClientLevel level, TunnelHeading heading, BlockPos feet, int blocks) {
      BlockPos cursor = feet;
      for (int i = 1; i <= blocks; i++) {
         cursor = heading.forwardBlock(cursor);
         BlockPos ground = cursor.below();
         if (isLiquidOrMagma(level, ground) || isFallingSolid(level, ground)) {
            return false;
         }
         if (level.getBlockState(ground).isAir()) {
            int drop = 0;
            for (int d = 0; d <= 8; d++) {
               BlockPos check = ground.below(d);
               if (level.getBlockState(check).isAir()) {
                  drop++;
               } else {
                  if (isLiquidOrMagma(level, check)) {
                     return false;
                  }
                  break;
               }
            }
            if (drop >= 2) {
               return false;
            }
         }
         for (int y = 1; y <= 3; y++) {
            if (isLiquidOrMagma(level, ground.below(y))) {
               return false;
            }
         }
      }
      return true;
   }

   private static boolean openCaveAhead(ClientLevel level, TunnelHeading heading, BlockPos feet, boolean twoHigh) {
      int air = 0;
      int solid = 0;
      BlockPos cursor = feet;
      for (int f = 1; f <= 5; f++) {
         cursor = heading.forwardBlock(cursor);
         for (int side = -1; side <= 1; side++) {
            BlockPos p = offsetSide(cursor, heading, side);
            BlockState feetState = level.getBlockState(p);
            if (feetState.isAir()) {
               air++;
            } else if (!isLiquidOrMagma(level, p) && !isFallingSolid(level, p)) {
               solid++;
            } else {
               air += 2;
            }
            if (twoHigh) {
               BlockState headState = level.getBlockState(p.above());
               if (headState.isAir()) {
                  air++;
               } else if (!isLiquidOrMagma(level, p.above()) && !isFallingSolid(level, p.above())) {
                  solid++;
               } else {
                  air += 2;
               }
            }
            if (level.getBlockState(p.below()).isAir()) {
               air += 2;
            }
         }
      }
      return air > solid * 2 + 4;
   }

   private static BlockPos offsetSide(BlockPos pos, TunnelHeading heading, int side) {
      if (side == 0) {
         return pos;
      }
      int lx = (int) Math.round(heading.leftX() * side);
      int lz = (int) Math.round(heading.leftZ() * side);
      return pos.offset(lx, 0, lz);
   }
}
