package dev.ferroe.util;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.RespawnAnchorBlock;

public final class BlockHelper {
   private BlockHelper() {
   }

   public static boolean isBlockAt(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.Block block) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      return mc.level != null && mc.level.getBlockState(pos).is(block);
   }

   public static boolean isAnchorCharged(net.minecraft.core.BlockPos pos) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      return isBlockAt(pos, net.minecraft.world.level.block.Blocks.RESPAWN_ANCHOR) && (Integer)mc.level.getBlockState(pos).getValue(net.minecraft.world.level.block.RespawnAnchorBlock.CHARGE) != 0;
   }

   public static boolean isAnchorUncharged(net.minecraft.core.BlockPos pos) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      return isBlockAt(pos, net.minecraft.world.level.block.Blocks.RESPAWN_ANCHOR) && (Integer)mc.level.getBlockState(pos).getValue(net.minecraft.world.level.block.RespawnAnchorBlock.CHARGE) == 0;
   }

   public static void interactBlock(net.minecraft.world.phys.BlockHitResult hit, boolean swing) {
      interactBlock(hit, net.minecraft.world.InteractionHand.MAIN_HAND, swing);
   }

   public static void interactBlock(net.minecraft.world.phys.BlockHitResult hit, net.minecraft.world.InteractionHand hand, boolean swing) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player != null && mc.gameMode != null) {
         net.minecraft.world.InteractionResult result = mc.gameMode.useItemOn(mc.player, hand, hit);
         if (result.consumesAction() && swing) {
            mc.player.swing(hand);
         }

      }
   }
}
