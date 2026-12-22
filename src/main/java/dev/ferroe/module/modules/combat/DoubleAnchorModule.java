package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.BlockHelper;
import dev.ferroe.util.InventoryHelper;
import dev.ferroe.util.KeybindUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Two-anchor sequence driven off the crosshair block. Runs as a fixed step
 * machine — anchor, charge, anchor, charge, then the totem slot to set it off —
 * with one step per tick plus the configured switch delay between them.
 */
public class DoubleAnchorModule extends Module {
   /** Steps are (swap, interact) pairs; the last one selects the totem slot. */
   private static final int LAST_STEP = 10;

   public final KeybindSetting activateKey = addSetting(new KeybindSetting(
         "Activate Key", "Hold to run the sequence — must be bound", KeybindSetting.NONE));
   public final SliderSetting switchDelay = addSetting(new SliderSetting(
         "Switch Delay", "Ticks between steps", 0.0, 0.0, 20.0, 1.0));
   public final SliderSetting totemSlot = addSetting(new SliderSetting(
         "Totem Slot", "Hotbar slot swapped to at the end (1-9)", 5.0, 1.0, 9.0, 1.0));

   private int delayCounter;
   private int step;
   private boolean anchoring;

   public DoubleAnchorModule() {
      super("Double Anchor", "Places and charges two respawn anchors at the crosshair", Category.COMBAT);
   }

   @Override
   protected void onEnable() {
      resetMacro();
   }

   @Override
   protected void onDisable() {
      resetMacro();
   }

   private void resetMacro() {
      delayCounter = 0;
      step = 0;
      anchoring = false;
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gameMode == null || mc.level == null || mc.screen != null) {
         return;
      }
      if (!hasRequiredItems(mc)) {
         resetMacro();
         return;
      }
      // Once started the sequence runs to completion even if the key is let go,
      // so a half-placed anchor is never left sitting there.
      if (!anchoring) {
         if (!KeybindUtil.activationHeld(activateKey, false)) {
            delayCounter = 0;
            return;
         }
         anchoring = true;
         step = 0;
      }

      if (!(mc.hitResult instanceof BlockHitResult hit)
            || BlockHelper.isBlockAt(hit.getBlockPos(), Blocks.AIR)) {
         resetMacro();
         return;
      }

      if (delayCounter < switchDelay.getInt()) {
         ++delayCounter;
         return;
      }
      delayCounter = 0;

      switch (step) {
         case 0, 4 -> InventoryHelper.swapToItem(Items.RESPAWN_ANCHOR);
         case 2, 6 -> InventoryHelper.swapToItem(Items.GLOWSTONE);
         case 1, 3, 7, 9 -> BlockHelper.interactBlock(hit, true);
         case 5 -> {
            // Second anchor placement is doubled up: the first click seats the
            // block, the second starts charging it in the same step.
            BlockHelper.interactBlock(hit, true);
            BlockHelper.interactBlock(hit, true);
         }
         case 8 -> InventoryHelper.selectHotbarSlot(totemSlot.getInt() - 1);
         default -> {
            resetMacro();
            return;
         }
      }
      if (++step > LAST_STEP) {
         resetMacro();
      }
   }

   /** Both ingredients must be on the hotbar — swapping only scans there. */
   private static boolean hasRequiredItems(Minecraft mc) {
      boolean anchor = false;
      boolean glowstone = false;
      for (int i = 0; i < 9; ++i) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(Items.RESPAWN_ANCHOR)) {
            anchor = true;
         } else if (stack.is(Items.GLOWSTONE)) {
            glowstone = true;
         }
      }
      return anchor && glowstone;
   }

   public boolean isAnchoring() {
      return anchoring;
   }


}
