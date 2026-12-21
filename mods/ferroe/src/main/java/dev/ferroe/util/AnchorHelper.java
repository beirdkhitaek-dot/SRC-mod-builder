package dev.ferroe.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Shared anchor-macro hit resolution and use-key suppression. */
public final class AnchorHelper {
   private AnchorHelper() {
   }

   public static void suppressUseKey(Minecraft client) {
      GhostInteract.suppressUseKey(client);
   }

   /** Live crosshair when still on {@code target}; otherwise null (ghost — no synthetic aim). */
   public static BlockHitResult resolveHit(Minecraft client, BlockPos target) {
      return GhostInteract.anchorHit(client, target);
   }

   /**
    * Re-click the same face the player used when activating — one fast click, no neighbor scan.
    * Works for air-replacing the anchor cell after detonation.
    */
   public static BlockHitResult placeHitFromContext(BlockPos placePos, BlockHitResult context) {
      if (context == null || context.getType() != HitResult.Type.BLOCK || placePos == null) {
         return null;
      }
      BlockPos clicked = context.getBlockPos();
      Direction face = context.getDirection();
      if (clicked.relative(face).equals(placePos)) {
         return new BlockHitResult(Vec3.atCenterOf(placePos), face, clicked, false);
      }
      if (clicked.equals(placePos)) {
         BlockPos support = placePos.relative(face.getOpposite());
         return new BlockHitResult(Vec3.atCenterOf(placePos), face, support, false);
      }
      return null;
   }
}
