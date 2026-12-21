package dev.ferroe.module.modules.misc;

import dev.ferroe.mixin.MinecraftAccessor;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import dev.ferroe.util.BlockHelper;

public class FastUseModule extends Module {
   public final BooleanSetting blocks = (BooleanSetting)this.addSetting(new BooleanSetting("Blocks", "Speed up block placement", true));
   public final BooleanSetting items = (BooleanSetting)this.addSetting(new BooleanSetting("Items", "Speed up throwables (pearls, snowballs, eggs, potions)", true));
   public final BooleanSetting onlyXp = (BooleanSetting)this.addSetting(new BooleanSetting("Only XP", "Restrict to XP bottles only", false));

   public FastUseModule() {
      super("Fast Place", "Removes item use cooldowns", Category.MISC);
   }

   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      // Menu pause — never strip the cooldown while a screen is open.
      if (mc.screen != null) {
         return;
      }
      if (mc.player != null && this.appliesTo(mc)) {
         MinecraftAccessor access = (MinecraftAccessor) mc;
         int delay = access.FerroeClient$getRightClickDelay();
         if (delay <= 0) {
            return;
         }
         // Vanilla uses 4 ticks after use — only clear that, never other cooldown values.
         if (delay == 4) {
            access.FerroeClient$setRightClickDelay(0);
         }
      }
   }

   private boolean appliesTo(Minecraft mc) {
      if (isChargingRespawnAnchor(mc)) {
         return false;
      }
      if (this.onlyXp.get()) {
         return isActiveUseItem(mc, Items.EXPERIENCE_BOTTLE);
      }
      return isPlacingOrThrowing(mc);
   }

   /** Glowstone on a respawn anchor is charging, not fast block placement. */
   private static boolean isChargingRespawnAnchor(Minecraft mc) {
      if (mc.player == null || !mc.player.getMainHandItem().is(Items.GLOWSTONE)) {
         return false;
      }
      if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
         return false;
      }
      return BlockHelper.isBlockAt(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR);
   }

   /** Main-hand use wins on right click; offhand only counts when main hand won't consume it. */
   private static boolean isActiveUseItem(Minecraft mc, Item target) {
      ItemStack main = mc.player.getMainHandItem();
      if (!main.isEmpty()) {
         return main.is(target);
      }
      return mc.player.getOffhandItem().is(target);
   }

   private boolean isPlacingOrThrowing(Minecraft mc) {
      ItemStack main = mc.player.getMainHandItem();
      if (!main.isEmpty()) {
         return isPlaceOrThrowItem(main.getItem());
      }
      ItemStack off = mc.player.getOffhandItem();
      return !off.isEmpty() && isPlaceOrThrowItem(off.getItem());
   }

   private boolean isPlaceOrThrowItem(Item item) {
      if (item instanceof BlockItem) {
         return this.blocks.get();
      }
      if (!this.items.get()) {
         return false;
      }
      return item == Items.ENDER_PEARL
            || item == Items.EXPERIENCE_BOTTLE
            || item == Items.SNOWBALL
            || item == Items.EGG
            || item instanceof ThrowablePotionItem;
   }
}
