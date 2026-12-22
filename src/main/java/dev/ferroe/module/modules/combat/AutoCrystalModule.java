package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.BlockHelper;
import dev.ferroe.util.GhostInteract;
import dev.ferroe.util.InventoryHelper;
import dev.ferroe.util.KeybindUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Crosshair crystal macro. Whatever the crosshair is on decides the action:
 * an obsidian/bedrock face gets a crystal placed on it, a crystal entity gets
 * hit. Placement and breaking run on independent delay counters, and neither
 * waits on the attack-cooldown meter — that is what keeps it fast.
 */
public class AutoCrystalModule extends Module {
   public final KeybindSetting activateKey = addSetting(new KeybindSetting(
         "Activate Key", "Hold to run the macro; leave unbound to run whenever enabled", KeybindSetting.NONE));
   public final SliderSetting placeDelay = addSetting(new SliderSetting(
         "Place Delay", "Ticks between crystal placements", 0.0, 0.0, 20.0, 1.0));
   public final SliderSetting breakDelay = addSetting(new SliderSetting(
         "Break Delay", "Ticks between crystal breaks", 0.0, 0.0, 20.0, 1.0));
   public final BooleanSetting autoSwap = addSetting(new BooleanSetting(
         "Auto Swap", "Switch to crystals instead of requiring them in hand", true));

   private int waitPlace;
   private int waitBreak;

   public AutoCrystalModule() {
      super("Auto Crystal", "Places and breaks crystals on obsidian at the crosshair", Category.COMBAT);
   }

   @Override
   protected void onEnable() {
      resetCounters();
   }

   @Override
   protected void onDisable() {
      resetCounters();
   }

   private void resetCounters() {
      waitPlace = 0;
      waitBreak = 0;
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gameMode == null || mc.level == null || mc.screen != null) {
         return;
      }
      if (waitPlace > 0) {
         waitPlace--;
      }
      if (waitBreak > 0) {
         waitBreak--;
      }
      // Never fight an active use action (eating, drawing a bow, charging).
      if (mc.player.isUsingItem()) {
         return;
      }
      if (!KeybindUtil.activationHeldOrAlways(activateKey)) {
         resetCounters();
         return;
      }
      if (autoSwap.get()) {
         InventoryHelper.swapToItem(Items.END_CRYSTAL);
      }
      if (!mc.player.getMainHandItem().is(Items.END_CRYSTAL)) {
         return;
      }
      // Stop vanilla from also firing a place on the same right-click.
      GhostInteract.suppressUseKey(mc);

      if (mc.hitResult instanceof EntityHitResult entityHit) {
         handleEntity(mc, entityHit);
      } else if (mc.hitResult instanceof BlockHitResult blockHit) {
         handlePlacement(mc, blockHit);
      }
   }

   private void handlePlacement(Minecraft mc, BlockHitResult hit) {
      if (hit.getType() != HitResult.Type.BLOCK || waitPlace > 0) {
         return;
      }
      BlockPos pos = hit.getBlockPos();
      if (!BlockHelper.isBlockAt(pos, net.minecraft.world.level.block.Blocks.OBSIDIAN)
            && !BlockHelper.isBlockAt(pos, net.minecraft.world.level.block.Blocks.BEDROCK)) {
         return;
      }
      // No range gate. mc.hitResult is produced by vanilla's own raycast, which
      // is already clamped to your reach, so a separate check only ever
      // disagreed with the server about what was placeable.
      if (!canPlaceOn(mc, pos)) {
         return;
      }
      BlockHelper.interactBlock(hit, true);
      waitPlace = Math.max(0, placeDelay.getInt());
   }

   private void handleEntity(Minecraft mc, EntityHitResult hit) {
      if (waitBreak > 0) {
         return;
      }
      Entity entity = hit.getEntity();
      if (!(entity instanceof EndCrystal) && !(entity instanceof Slime)) {
         return;
      }
      mc.gameMode.attack(mc.player, entity);
      mc.player.swing(InteractionHand.MAIN_HAND);
      waitBreak = Math.max(0, breakDelay.getInt());
   }

   /** A crystal needs two clear blocks above the base and nothing standing there. */
   private static boolean canPlaceOn(Minecraft mc, BlockPos pos) {
      BlockPos above = pos.above();
      if (!mc.level.getBlockState(above).isAir()) {
         return false;
      }
      AABB space = new AABB(
            above.getX(), above.getY(), above.getZ(),
            above.getX() + 1.0, above.getY() + 2.0, above.getZ() + 1.0);
      return mc.level.getEntities((Entity) null, space, e -> true).isEmpty();
   }
}
