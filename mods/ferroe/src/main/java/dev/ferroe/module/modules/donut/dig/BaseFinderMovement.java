package dev.ferroe.module.modules.donut.dig;

import dev.ferroe.module.modules.misc.FreecamModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;

/** Body-only locomotion — works with Freecam (camera stays detached). */
public final class BaseFinderMovement {
   private BaseFinderMovement() {
   }

   public record Locomotion(
         boolean forward,
         boolean back,
         boolean left,
         boolean right,
         boolean jump,
         boolean sneak,
         boolean sprint) {
      public static final Locomotion NONE = new Locomotion(false, false, false, false, false, false, false);
   }

   public static void apply(Minecraft mc, Locomotion loc) {
      if (mc == null || mc.options == null) {
         return;
      }
      FreecamModule freecam = FreecamModule.get();
      if (freecam != null && freecam.isActive()) {
         freecam.setAutopilotLatches(
               loc.forward(),
               loc.back(),
               loc.left(),
               loc.right(),
               loc.jump(),
               loc.sneak(),
               loc.sprint());
         FreecamModule.reapplyBodyInput(mc);
         return;
      }
      Options o = mc.options;
      o.keyUp.setDown(loc.forward());
      o.keyDown.setDown(loc.back());
      o.keyLeft.setDown(loc.left());
      o.keyRight.setDown(loc.right());
      o.keyJump.setDown(loc.jump());
      o.keyShift.setDown(loc.sneak());
      o.keySprint.setDown(loc.sprint());
   }

   public static void release(Minecraft mc) {
      apply(mc, Locomotion.NONE);
   }

   /**
    * Walk along a world-space heading using WASD relative to {@code movementYaw}
    * (defaults to the player's current yaw).
    */
   public static Locomotion locomotionAlongHeading(Minecraft mc, double forwardX, double forwardZ,
         boolean crouch, boolean smart) {
      if (mc == null || mc.player == null) {
         return Locomotion.NONE;
      }
      LocalPlayer player = mc.player;
      Locomotion loc = locomotionAlongHeading(forwardX, forwardZ, crouch, smart, player.getYRot());
      if (!smart) {
         return loc;
      }
      boolean jump = player.onGround() && (player.horizontalCollision || player.isInWater());
      return new Locomotion(loc.forward(), loc.back(), loc.left(), loc.right(), jump, loc.sneak(), loc.sprint());
   }

   public static Locomotion locomotionAlongHeading(double forwardX, double forwardZ,
         boolean crouch, boolean smart, float movementYaw) {
      double pyaw = Math.toRadians(movementYaw);
      double px = -Math.sin(pyaw);
      double pz = Math.cos(pyaw);
      double rx = pz;
      double rz = -px;

      double forwardDot = forwardX * px + forwardZ * pz;
      double rightDot = forwardX * rx + forwardZ * rz;

      boolean forward = forwardDot > 0.18;
      boolean back = forwardDot < -0.18;
      boolean right = rightDot > 0.18;
      boolean left = rightDot < -0.18;

      boolean jump = false;
      boolean sprint = smart && !crouch && (forward || back);

      return new Locomotion(forward, back, left, right, jump, crouch, sprint);
   }

   public static void walkAlongHeading(Minecraft mc, double forwardX, double forwardZ,
         boolean crouch, boolean smart) {
      apply(mc, locomotionAlongHeading(mc, forwardX, forwardZ, crouch, smart));
   }

   /** Hold W only — body faces tunnel heading while walking, so this stays on-axis. */
   public static Locomotion tunnelForward(boolean crouch) {
      return new Locomotion(true, false, false, false, false, crouch, false);
   }

   public static void stopAttack(Minecraft mc) {
      if (mc != null && mc.options != null) {
         mc.options.keyAttack.setDown(false);
      }
      if (mc != null && mc.gameMode != null) {
         mc.gameMode.stopDestroyBlock();
      }
   }

   /**
    * True when the player is in water, including flowing or partial source blocks
    * that {@code isInWater()} alone can miss.
    */
   public static boolean touchingWater(Minecraft mc, LocalPlayer player) {
      if (player == null) {
         return false;
      }
      if (player.isInWater() || player.isUnderWater()) {
         return true;
      }
      ClientLevel level = mc.level;
      if (level == null) {
         return false;
      }
      BlockPos feet = player.blockPosition();
      if (level.getFluidState(feet).is(FluidTags.WATER)) {
         return true;
      }
      if (level.getFluidState(feet.above()).is(FluidTags.WATER)) {
         return true;
      }
      return level.getFluidState(feet.below()).is(FluidTags.WATER);
   }
}
