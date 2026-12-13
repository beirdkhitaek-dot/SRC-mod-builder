package com.petey.paid.mixin;


import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import com.petey.addon.modules.TunnelFlyModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class TunnelFlyWindowMoveMixin {
   @ModifyVariable(
      method = {"move"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private Vec3d modifySelfMoveDelta(Vec3d var1, MovementType var2, Vec3d var3) {
      if (var2 == MovementType.SELF && (Object)this == MinecraftClient.getInstance().player) {
         Vec3d var4 = TunnelFlyModule.getWindowMoveOverride();
         return var4 != null ? var4 : var1;
      } else {
         return var1;
      }
   }
}
