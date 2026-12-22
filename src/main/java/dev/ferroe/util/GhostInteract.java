package dev.ferroe.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ghost-client interaction rules: live crosshair hits only, no silent/synthetic placement.
 */
public final class GhostInteract {
   private GhostInteract() {
   }

   public static void suppressUseKey(Minecraft client) {
      if (client != null && client.options != null) {
         client.options.keyUse.setDown(false);
      }
   }

   public static BlockHitResult liveBlockHit(Minecraft client) {
      if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
         return hit;
      }
      return null;
   }

   /** Generic block placement — uses the face you are looking at. */
   public static BlockHitResult blockPlaceHit(Minecraft client, BlockHitResult live) {
      if (client == null || client.level == null || live == null) {
         return null;
      }
      BlockPos clicked = live.getBlockPos();
      BlockState state = client.level.getBlockState(clicked);
      if (state.isAir()) {
         return null;
      }
      BlockPos placePos = state.canBeReplaced() ? clicked : clicked.relative(live.getDirection());
      if (!client.level.getBlockState(placePos).canBeReplaced()) {
         return null;
      }
      return live;
   }

   /** End-crystal base click — obsidian/bedrock under crosshair (any face on the base block). */
   public static BlockHitResult crystalBaseHit(Minecraft client, BlockHitResult live) {
      if (client == null || client.level == null || live == null) {
         return null;
      }
      BlockPos base = live.getBlockPos();
      BlockState state = client.level.getBlockState(base);
      if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK)) {
         return null;
      }
      return live;
   }

   /**
    * Prefer live top-face aim; if you hit the side of the base, use the top face of that block
    * (valid vanilla placement — you still must be looking at the obsidian/bedrock).
    */
   public static BlockHitResult crystalBaseHitPreferTop(Minecraft client, BlockHitResult live) {
      BlockHitResult base = crystalBaseHit(client, live);
      if (base == null) {
         return null;
      }
      if (base.getDirection() == Direction.UP) {
         return base;
      }
      BlockPos pos = base.getBlockPos();
      Vec3 top = Vec3.atCenterOf(pos).add(0.0, 0.5, 0.0);
      return new BlockHitResult(top, Direction.UP, pos, false);
   }

   /** Anchor charge/detonate — crosshair must be on the anchor block. */
   public static BlockHitResult anchorHit(Minecraft client, BlockPos anchorPos) {
      if (anchorPos == null) {
         return null;
      }
      BlockHitResult live = liveBlockHit(client);
      if (live == null || !live.getBlockPos().equals(anchorPos)) {
         return null;
      }
      if (!BlockHelper.isBlockAt(anchorPos, Blocks.RESPAWN_ANCHOR)) {
         return null;
      }
      return live;
   }
}
