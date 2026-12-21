package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.InventoryHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * On sword/axe hit: swap to mace for the same attack window so mace damage
 * registers while sword attack cooldown applies, then swap back after delay.
 */
public class MaceSwapModule extends Module {
   public static volatile MaceSwapModule INSTANCE;

   public final BooleanSetting windBurst = addSetting(new BooleanSetting(
         "Wind Burst", "Only swap to maces with Wind Burst", false));
   public final BooleanSetting breach = addSetting(new BooleanSetting(
         "Breach", "Only swap to maces with Breach", false));
   public final BooleanSetting onlySword = addSetting(new BooleanSetting(
         "Only Sword", "Only trigger while holding a sword", false));
   public final BooleanSetting onlyAxe = addSetting(new BooleanSetting(
         "Only Axe", "Only trigger while holding an axe", false));
   public final BooleanSetting switchBack = addSetting(new BooleanSetting(
         "Switch Back", "Return to previous weapon after hit", true));
   public final SliderSetting switchDelay = addSetting(new SliderSetting(
         "Switch Delay", "Milliseconds before switching back", 0.0, 0.0, 500.0, 10.0, "ms"));
   public final BooleanSetting mobs = addSetting(new BooleanSetting(
         "Mobs", "Also swap on mob hits", false));

   private int savedSlot = -1;
   private long swapBackAt;

   public MaceSwapModule() {
      super("Mace Swap", "Swap to mace on sword hit for mace damage", Category.COMBAT);
      INSTANCE = this;
   }

   public static void onPlayerAttack(Player player, Entity target) {
      MaceSwapModule m = INSTANCE;
      if (m == null || !m.isEnabled() || player == null || target == null) {
         return;
      }
      if (!(target instanceof LivingEntity living) || !living.isAlive()) {
         return;
      }
      if (target == player) {
         return;
      }
      if (target instanceof Player) {
         // players always valid
      } else if (m.mobs.get() && target instanceof Mob) {
         // ok
      } else {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.screen != null) {
         return;
      }

      int current = player.getInventory().getSelectedSlot();
      ItemStack held = player.getMainHandItem();
      if (!m.weaponGate(held)) {
         return;
      }

      int maceSlot = m.findMaceSlot();
      if (maceSlot < 0 || current == maceSlot) {
         return;
      }

      m.savedSlot = current;
      InventoryHelper.selectHotbarSlot(maceSlot);
   }

   public static void onAttackFinished() {
      MaceSwapModule m = INSTANCE;
      if (m == null || !m.isEnabled() || m.savedSlot < 0) {
         return;
      }
      if (!m.switchBack.get()) {
         m.savedSlot = -1;
         return;
      }
      long delay = m.switchDelay.getInt();
      if (delay <= 0L) {
         m.restoreSlot();
      } else {
         m.swapBackAt = System.currentTimeMillis() + delay;
      }
   }

   @Override
   protected void onDisable() {
      restoreSlot();
   }

   @Override
   public void onTick() {
      if (!switchBack.get() || savedSlot < 0) {
         return;
      }
      if (System.currentTimeMillis() < swapBackAt) {
         return;
      }
      restoreSlot();
   }

   private void restoreSlot() {
      if (savedSlot >= 0) {
         InventoryHelper.selectHotbarSlot(savedSlot);
         savedSlot = -1;
      }
      swapBackAt = 0L;
   }

   private boolean weaponGate(ItemStack held) {
      if (held.isEmpty()) {
         return false;
      }
      boolean sword = isSword(held.getItem());
      boolean axe = held.getItem() instanceof AxeItem;
      if (onlySword.get() && !sword) {
         return false;
      }
      if (onlyAxe.get() && !axe) {
         return false;
      }
      if (!onlySword.get() && !onlyAxe.get()) {
         return sword || axe;
      }
      return true;
   }

   private static boolean isSword(net.minecraft.world.item.Item item) {
      return item == Items.WOODEN_SWORD || item == Items.STONE_SWORD || item == Items.IRON_SWORD
            || item == Items.GOLDEN_SWORD || item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD;
   }

   private int findMaceSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return -1;
      }
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!stack.is(Items.MACE)) {
            continue;
         }
         if (windBurst.get() && !hasEnchantment(stack, "wind_burst")) {
            continue;
         }
         if (breach.get() && !hasEnchantment(stack, "breach")) {
            continue;
         }
         return i;
      }
      return -1;
   }

   private static boolean hasEnchantment(ItemStack stack, String path) {
      var enchants = stack.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
            net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
      for (var holder : enchants.keySet()) {
         var key = holder.unwrapKey();
         if (key.isPresent() && path.equals(key.get().identifier().getPath())) {
            return true;
         }
      }
      return false;
   }
}
