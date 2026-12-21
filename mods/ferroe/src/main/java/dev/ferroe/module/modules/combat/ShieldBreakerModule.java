package dev.ferroe.module.modules.combat;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.util.InventoryHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.HitResult;

public class ShieldBreakerModule extends Module {
   public final BooleanSetting switchBack = (BooleanSetting)this.addSetting(new BooleanSetting("Switch Back", "Return to your previous slot after breaking the shield", true));
   public final ModeSetting axePriority = (ModeSetting)this.addSetting(new ModeSetting("Axe Priority", "Which axe to pick from inventory", "Best", new String[]{"Best", "Nearest"}));
   public final SliderSetting switchDelay = (SliderSetting)this.addSetting(new SliderSetting("Switch Delay", "Ticks to wait before switching back after the hit", (double)150.0F, (double)0.0F, (double)500.0F, (double)10.0F));
   private int previousSlot = -1;
   private int tickCounter;
   private boolean waitingToSwapBack;
   private boolean pendingAttack;
   private Player pendingTarget;

   public ShieldBreakerModule() {
      super("Shield Breaker", "Auto-switch to axe when target is blocking", Category.COMBAT);
   }

   protected void onEnable() {
      this.resetState();
   }

   protected void onDisable() {
      this.resetState();
   }

   public void onTick() {
      net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
      if (client.player != null && client.gameMode != null) {
         if (this.waitingToSwapBack) {
            ++this.tickCounter;
            int delayTicks = Math.max(1, this.switchDelay.getInt() / 50);
            if (this.tickCounter >= delayTicks) {
               InventoryHelper.swap(this.previousSlot);
               this.resetState();
            }
         } else if (this.pendingAttack) {
            if (this.pendingTarget != null && client.player.getMainHandItem().getItem() instanceof AxeItem) {
               client.gameMode.attack(client.player, pendingTarget);
               client.player.swing(InteractionHand.MAIN_HAND);
            }
            this.pendingAttack = false;
            this.pendingTarget = null;
            if (switchBack.get()) {
               this.waitingToSwapBack = true;
               this.tickCounter = 0;
            }
         } else if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.ENTITY) {
            if (client.player.getAttackStrengthScale(0.5F) < 1.0F) {
               return;
            }
            net.minecraft.world.entity.Entity var3 = ((net.minecraft.world.phys.EntityHitResult)client.hitResult).getEntity();
            if (var3 instanceof net.minecraft.world.entity.player.Player) {
               net.minecraft.world.entity.player.Player targetPlayer = (net.minecraft.world.entity.player.Player)var3;
               if (targetPlayer.isBlocking() && !(client.player.getMainHandItem().getItem() instanceof net.minecraft.world.item.AxeItem)) {
                  int axeSlot = this.findAxeSlot(client);
                  if (axeSlot != -1) {
                     this.previousSlot = client.player.getInventory().getSelectedSlot();
                     InventoryHelper.swap(axeSlot);
                     this.pendingTarget = targetPlayer;
                     this.pendingAttack = true;
                  }
               }
            }
         }

      }
   }

   private int findAxeSlot(net.minecraft.client.Minecraft client) {
      if (this.axePriority.is("Nearest")) {
         for(int i = 0; i < 9; ++i) {
            if (client.player.getInventory().getItem(i).getItem() instanceof net.minecraft.world.item.AxeItem) {
               return i;
            }
         }

         return -1;
      } else {
         int bestSlot = -1;
         float bestDamage = -1.0F;

         for(int i = 0; i < 9; ++i) {
            net.minecraft.world.item.ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.getItem() instanceof net.minecraft.world.item.AxeItem) {
               float damage = this.getAxeTier(stack);
               if (damage > bestDamage) {
                  bestDamage = damage;
                  bestSlot = i;
               }
            }
         }

         return bestSlot;
      }
   }

   private float getAxeTier(net.minecraft.world.item.ItemStack stack) {
      if (stack.is(net.minecraft.world.item.Items.NETHERITE_AXE)) {
         return 5.0F;
      } else if (stack.is(net.minecraft.world.item.Items.DIAMOND_AXE)) {
         return 4.0F;
      } else if (stack.is(net.minecraft.world.item.Items.IRON_AXE)) {
         return 3.0F;
      } else if (stack.is(net.minecraft.world.item.Items.GOLDEN_AXE)) {
         return 2.0F;
      } else if (stack.is(net.minecraft.world.item.Items.STONE_AXE)) {
         return 1.0F;
      } else {
         return stack.is(net.minecraft.world.item.Items.WOODEN_AXE) ? 0.0F : -1.0F;
      }
   }

   private void resetState() {
      this.previousSlot = -1;
      this.tickCounter = 0;
      this.waitingToSwapBack = false;
      this.pendingAttack = false;
      this.pendingTarget = null;
   }
}
