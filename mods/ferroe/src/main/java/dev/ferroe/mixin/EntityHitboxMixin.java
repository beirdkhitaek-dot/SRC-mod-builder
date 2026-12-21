package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hitbox hooks for combat reach.
 * <p>
 * <b>Why the pick radius rather than the bounding box.</b> An entity's bounding
 * box is its <i>physical</i> box — it drives collision, entity push-apart, and
 * whether you fit through a gap. Inflating that made every other entity wider
 * to walk into, so you got shoved around and wedged in doorways, and none of it
 * matched what the server thought your surroundings were. That is the
 * "messes with the player" behaviour.
 * <p>
 * The pick radius is targeting-only. Vanilla's entity raycast does
 * {@code entity.getBoundingBox().inflate(entity.getPickRadius())}, so widening
 * it lets the crosshair grab someone slightly off-centre while collision,
 * movement and the server's view all stay exactly vanilla.
 */
@Mixin({Entity.class})
public class EntityHitboxMixin {
   /**
    * Widen the aim box for <em>other players only</em>. Mobs and objects are
    * left alone so the module does what it says, and your own entity is never
    * touched.
    */
   @ModifyReturnValue(
      method = {"getPickRadius"},
      at = {@At("RETURN")}
   )
   private float FerroeClient$expandPickRadius(float original) {
      // HitBox module disabled (.java.disabled) — vanilla pick radius only.
      return original;
   }

   /**
    * Report other players as standing so their box keeps full height while they
    * sneak, crawl or swim. Pose feeds the client-side box wholesale, so this
    * also affects how they render — that is inherent to the technique and why
    * it is a separate opt-in module.
    */
   @ModifyReturnValue(
      method = {"getPose"},
      at = {@At("RETURN")}
   )
   private Pose FerroeClient$staticPose(Pose original) {
      Entity self = (Entity) (Object) this;
      if (!(self instanceof Player) || self == Minecraft.getInstance().player) {
         return original;
      }
      ModuleManager modules = FerroeClient.modules();
      if (modules == null || modules.staticHitBoxes == null || !modules.staticHitBoxes.isEnabled()) {
         return original;
      }
      return Pose.STANDING;
   }
}
