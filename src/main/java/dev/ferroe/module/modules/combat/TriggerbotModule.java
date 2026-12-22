package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.CombatHelper;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class TriggerbotModule extends Module {
   public final BooleanSetting onLeftClick = addSetting(new BooleanSetting(
         "On Left Click", "Only attack while holding attack key", false));
   public final SliderSetting hitDelayMin = addSetting(new SliderSetting(
         "Hit Delay Min", "Minimum delay between attacks (ticks)", 9.0, 0.0, 500.0, 1.0));
   public final SliderSetting hitDelayMax = addSetting(new SliderSetting(
         "Hit Delay Max", "Maximum delay between attacks (ticks)", 11.0, 0.0, 500.0, 1.0));
   public final BooleanSetting checkShield = addSetting(new BooleanSetting(
         "Check Shield", "Skip players blocking with a shield", false));
   public final BooleanSetting whileAscending = addSetting(new BooleanSetting(
         "While Ascending", "Allow hits while moving upward", false));
   public final BooleanSetting samePlayer = addSetting(new BooleanSetting(
         "Same Player", "Stay locked on current target until it dies", true));
   public final BooleanSetting onlyCrit = addSetting(new BooleanSetting(
         "Only Crit", "Only attack while falling for crits", false));
   public final BooleanSetting allEntities = addSetting(new BooleanSetting(
         "All Entities", "Target any living entity", false));
   public final BooleanSetting mobs = addSetting(new BooleanSetting(
         "Mobs", "Include mobs when All Entities is off", false));
   public final BooleanSetting onlyItem = addSetting(new BooleanSetting(
         "Only Item", "Require a held item", true));
   public final BooleanSetting weaponOnly = addSetting(new BooleanSetting(
         "Weapon Only", "Require sword/axe/trident/mace in main hand", false));
   public final BooleanSetting waitCooldown = addSetting(new BooleanSetting(
         "Wait Cooldown", "Respect attack cooldown", true));
   public final SliderSetting chancePct = addSetting(new SliderSetting(
         "Chance", "Random chance to attack each tick", 100.0, 0.0, 100.0, 1.0, "%"));

   private final Random rng = new Random();
   private long nextAttackAt;
   private LivingEntity lastTarget;

   public TriggerbotModule() {
      super("Trigger Bot", "Attacks when your crosshair is on an entity", Category.COMBAT);
   }

   @Override
   protected void onDisable() {
      lastTarget = null;
      nextAttackAt = 0L;
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gameMode == null || mc.screen != null) {
         return;
      }
      if (onLeftClick.get() && !mc.options.keyAttack.isDown()) {
         return;
      }
      if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.ENTITY) {
         return;
      }
      if (!(((EntityHitResult) mc.hitResult).getEntity() instanceof LivingEntity target)) {
         return;
      }
      if (!target.isAlive() || target.isRemoved() || target == mc.player) {
         return;
      }

      if (!allEntities.get() && !CombatHelper.isValidTarget(target, mobs.get())) {
         return;
      }

      if (samePlayer.get() && lastTarget != null && lastTarget.isAlive()
            && !lastTarget.isRemoved() && lastTarget != target) {
         return;
      }

      if (checkShield.get() && target instanceof Player sp && sp.isBlocking()
            && sp.getUseItem().is(Items.SHIELD)) {
         return;
      }

      if (!whileAscending.get() && mc.player.getDeltaMovement().y > 0.08) {
         return;
      }

      if (onlyCrit.get()) {
         boolean falling = !mc.player.onGround() && mc.player.fallDistance > 0.0F
               && !mc.player.onClimbable() && !mc.player.isInWater()
               && mc.player.getVehicle() == null;
         if (!falling) {
            return;
         }
      }

      if (weaponOnly.get() && !isWeaponMainHand(mc.player.getMainHandItem())) {
         return;
      }
      if (onlyItem.get() && mc.player.getMainHandItem().isEmpty()) {
         return;
      }
      if (waitCooldown.get() && mc.player.getAttackStrengthScale(0.0F) < 1.0F) {
         return;
      }
      if (rng.nextDouble() * 100.0 > chancePct.get()) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now < nextAttackAt) {
         return;
      }

      mc.gameMode.attack(mc.player, target);
      mc.player.swing(InteractionHand.MAIN_HAND);
      lastTarget = target;

      double lo = Math.min(hitDelayMin.get(), hitDelayMax.get());
      double hi = Math.max(hitDelayMin.get(), hitDelayMax.get());
      long delayTicks = (long) (lo + rng.nextDouble() * Math.max(0.0, hi - lo));
      nextAttackAt = now + Math.max(0L, delayTicks) * 50L;
   }

   private static boolean isWeaponMainHand(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      }
      String id = stack.getItem().toString().toLowerCase(Locale.ROOT);
      return id.contains("sword") || stack.getItem() instanceof AxeItem
            || id.contains("trident") || stack.is(Items.MACE);
   }
}
