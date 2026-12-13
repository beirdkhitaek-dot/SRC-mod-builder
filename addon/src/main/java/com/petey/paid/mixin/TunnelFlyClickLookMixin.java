package com.petey.paid.mixin;


import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.TunnelFlyModule;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class TunnelFlyClickLookMixin {
   @Unique
   private float petey$yaw;
   @Unique
   private float petey$pitch;
   @Unique
   private boolean petey$looked;

   @Inject(
      method = {"interactItem"},
      at = {@At("HEAD")},
      require = 0
   )
   private void onInteractItemHead(PlayerEntity var1, Hand var2, CallbackInfoReturnable<ActionResult> var3) {
      float[] var4 = TunnelFlyModule.getServerLookForClick(var1);
      if (var4 != null) {
         this.petey$yaw = var1.getYaw();
         this.petey$pitch = var1.getPitch();
         this.petey$looked = true;
         var1.setYaw(var4[0]);
         var1.setPitch(var4[1]);
      }
   }

   @Inject(
      method = {"interactItem"},
      at = {@At("RETURN")},
      require = 0
   )
   private void onInteractItemReturn(PlayerEntity var1, Hand var2, CallbackInfoReturnable<ActionResult> var3) {
      if (this.petey$looked) {
         this.petey$looked = false;
         var1.setYaw(this.petey$yaw);
         var1.setPitch(this.petey$pitch);
      }
   }
}
