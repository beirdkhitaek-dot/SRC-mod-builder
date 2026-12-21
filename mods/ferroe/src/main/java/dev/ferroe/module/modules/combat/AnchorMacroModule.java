package dev.ferroe.module.modules.combat;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.BlockHelper;
import dev.ferroe.util.CombatHelper;
import dev.ferroe.util.ExplosionUtil;
import dev.ferroe.util.GhostInteract;
import dev.ferroe.util.InventoryHelper;
import dev.ferroe.util.KeybindUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Charge-and-detonate respawn anchors: glowstone charge → totem slot → detonate.
 * Optional auto-target finds the nearest charged anchor in reach.
 */
public class AnchorMacroModule extends Module {
   public final SliderSetting switchDelay = addSetting(new SliderSetting(
         "Switch Delay", "Ticks after hotbar swap", 0.0, 0.0, 20.0, 1.0));
   public final SliderSetting glowstoneDelay = addSetting(new SliderSetting(
         "Glowstone Delay", "Ticks before charging anchor", 0.0, 0.0, 20.0, 1.0));
   public final SliderSetting explodeDelay = addSetting(new SliderSetting(
         "Explode Delay", "Ticks before detonating charged anchor", 0.0, 0.0, 20.0, 1.0));
   public final SliderSetting totemSlot = addSetting(new SliderSetting(
         "Totem Slot", "Hotbar slot used to detonate (1–9)", 1.0, 1.0, 9.0, 1.0));

   private int wait;

   public AnchorMacroModule() {
      super("Anchor Macro", "Places, charges, and detonates respawn anchors at crosshair", Category.COMBAT);
   }

   @Override
   protected void onDisable() {
      wait = 0;
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gameMode == null || mc.level == null) {
         return;
      }
      if (paused(mc)) {
         return;
      }
      if (!rightClickHeld(mc)) {
         return;
      }
      if (wait > 0) {
         wait--;
         return;
      }

      GhostInteract.suppressUseKey(mc);

      BlockPos anchorPos = resolveAnchorPos(mc);
      if (anchorPos == null) {
         return;
      }

      if (BlockHelper.isBlockAt(anchorPos, Blocks.RESPAWN_ANCHOR)) {
         if (BlockHelper.isAnchorUncharged(anchorPos)) {
            chargeAnchor(mc, anchorPos);
         } else {
            detonateAnchor(mc, anchorPos);
         }
         return;
      }

      if (InventoryHelper.swapToItem(Items.RESPAWN_ANCHOR)) {
         BlockHitResult live = GhostInteract.liveBlockHit(mc);
         if (live != null) {
            BlockHelper.interactBlock(live, true);
            wait = switchDelay.getInt();
         }
      }
   }

   private void chargeAnchor(Minecraft mc, BlockPos pos) {
      int gs = InventoryHelper.getHotbarSlot(Items.GLOWSTONE);
      if (gs < 0) {
         return;
      }
      if (mc.player.getInventory().getSelectedSlot() != gs) {
         InventoryHelper.swap(gs);
         wait = switchDelay.getInt();
         return;
      }
      BlockHitResult hit = interactHit(mc, pos);
      if (hit != null) {
         BlockHelper.interactBlock(hit, true);
         wait = glowstoneDelay.getInt();
      }
   }

   private void detonateAnchor(Minecraft mc, BlockPos pos) {
      int slot = totemSlotIndex();
      if (mc.player.getInventory().getSelectedSlot() != slot) {
         InventoryHelper.swap(slot);
         wait = switchDelay.getInt();
         return;
      }
      BlockHitResult hit = interactHit(mc, pos);
      if (hit != null) {
         BlockHelper.interactBlock(hit, true);
         wait = explodeDelay.getInt();
      }
   }

   private BlockHitResult interactHit(Minecraft mc, BlockPos pos) {
      BlockHitResult live = GhostInteract.anchorHit(mc, pos);
      if (live != null) {
         return live;
      }
      return null;
   }

   /** Crosshair only — the anchor you are looking at, or nothing. */
   /**
    * Right mouse runs the macro. Held food or a shield with RMB down means you
    * are eating or blocking, not anchoring, so the macro stays out of the way.
    */
   private static boolean rightClickHeld(Minecraft mc) {
      boolean rmb = org.lwjgl.glfw.GLFW.glfwGetMouseButton(
            mc.getWindow().handle(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT) == 1;
      if (!rmb) {
         return false;
      }
      return !usingFoodOrShield(mc);
   }

   private static boolean usingFoodOrShield(Minecraft mc) {
      for (net.minecraft.world.item.ItemStack stack :
            new net.minecraft.world.item.ItemStack[]{mc.player.getMainHandItem(), mc.player.getOffhandItem()}) {
         if (stack.has(net.minecraft.core.component.DataComponents.FOOD)
               || stack.getItem() instanceof net.minecraft.world.item.ShieldItem) {
            return true;
         }
      }
      return false;
   }

   private BlockPos resolveAnchorPos(Minecraft mc) {
      BlockHitResult live = GhostInteract.liveBlockHit(mc);
      if (live != null && BlockHelper.isBlockAt(live.getBlockPos(), Blocks.RESPAWN_ANCHOR)) {
         return live.getBlockPos().immutable();
      }
      return null;
   }

   private int totemSlotIndex() {
      return Math.max(0, Math.min(8, totemSlot.getInt() - 1));
   }

   private static boolean paused(Minecraft mc) {
      if (mc.screen != null || mc.player.isUsingItem()) {
         return true;
      }
      if (FerroeClient.modules() != null && FerroeClient.modules().freecam != null
            && FerroeClient.modules().freecam.isEnabled()) {
         return true;
      }
      return false;
   }

}

