package com.petey.paid.mixin;


import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.SpawnerExtractorModule;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class EnderChestPlaceMixin {
   @Unique
   private BlockPos petey$enderChestAt;

   @Inject(
      method = {"interactBlock"},
      at = {@At("HEAD")},
      require = 0
   )
   private void onInteractBlockHead(ClientPlayerEntity var1, Hand var2, BlockHitResult var3, CallbackInfoReturnable<ActionResult> var4) {
      this.petey$enderChestAt = var1.getStackInHand(var2).isOf(Items.ENDER_CHEST)
         ? new ItemPlacementContext(new ItemUsageContext(var1, var2, var3)).getBlockPos().toImmutable()
         : null;
   }

   @Inject(
      method = {"interactBlock"},
      at = {@At("RETURN")},
      require = 0
   )
   private void onInteractBlockReturn(ClientPlayerEntity var1, Hand var2, BlockHitResult var3, CallbackInfoReturnable<ActionResult> var4) {
      if (this.petey$enderChestAt != null && ((ActionResult)var4.getReturnValue()).isAccepted()) {
         SpawnerExtractorModule.markPlacedEnderChest(this.petey$enderChestAt);
      }

      this.petey$enderChestAt = null;
   }
}
