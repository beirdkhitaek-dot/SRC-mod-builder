package com.pvpranked.mixin.client;

import com.pvpranked.FaithfulMace;
import com.pvpranked.item.ModItems;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.data.models.ItemModelGenerators;
import net.minecraft.data.models.model.ModelTemplate;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin({ItemModelGenerators.class})
public abstract class MaceModelRegisterMixin {
   @Shadow
   public abstract void method_25733(Item var1, ModelTemplate var2);

   @Inject(
      method = {"register()V"},
      at = {@At("HEAD")}
   )
   private void registerMaceModel(CallbackInfo ci) {
      this.method_25733(ModItems.MACE, FaithfulMace.HANDHELD_MACE);
   }
}
