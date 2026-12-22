package dev.ferroe.module.modules.donut.dig;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Soft, human-like look turns — spring-smoothed, no per-tick jitter or settle drift.
 */
public final class BaseFinderRotation {
   private static float yawVel;
   private static float pitchVel;

   private BaseFinderRotation() {
   }

   public static void reset() {
      yawVel = 0.0F;
      pitchVel = 0.0F;
   }

   /**
    * Ease look toward a target. {@code degPerTick} is a soft speed budget (not a hard snap).
    * Near the target the camera settles and stops micro-correcting.
    */
   public static void smoothToward(LocalPlayer player, float targetYaw, float targetPitch, float degPerTick) {
      if (player == null || degPerTick <= 0.0F) {
         return;
      }

      float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
      float pitchDiff = targetPitch - player.getXRot();
      float yawMag = Math.abs(yawDiff);
      float pitchMag = Math.abs(pitchDiff);

      // Deadzone: already on target — bleed velocity and stop fighting the view.
      if (yawMag < 0.4F && pitchMag < 0.4F) {
         yawVel *= 0.55F;
         pitchVel *= 0.55F;
         if (Math.abs(yawVel) < 0.02F && Math.abs(pitchVel) < 0.02F) {
            yawVel = 0.0F;
            pitchVel = 0.0F;
            return;
         }
      }

      // Soft cap — settings felt like max turn rate; keep them well under that.
      float maxSpeed = Math.max(0.35F, degPerTick * 0.38F);
      float accel = maxSpeed * 0.16F;

      float desiredYaw = Mth.clamp(yawDiff, -maxSpeed, maxSpeed);
      float desiredPitch = Mth.clamp(pitchDiff, -maxSpeed * 0.85F, maxSpeed * 0.85F);

      // Ease more when close so it doesn't overshoot and oscillate.
      float near = Math.min(1.0F, (yawMag + pitchMag) / 28.0F);
      desiredYaw *= 0.35F + 0.65F * near;
      desiredPitch *= 0.35F + 0.65F * near;

      yawVel = approach(yawVel, desiredYaw, accel);
      pitchVel = approach(pitchVel, desiredPitch, accel);

      player.setYRot(player.getYRot() + yawVel);
      player.setXRot(Mth.clamp(player.getXRot() + pitchVel, -90.0F, 90.0F));
   }

   /** Hold a locked look with the same soft easing (tunnel bore angle). */
   public static void holdLook(LocalPlayer player, float yaw, float pitch, float degPerTick) {
      smoothToward(player, yaw, pitch, degPerTick);
   }

   private static float approach(float current, float target, float maxDelta) {
      float d = target - current;
      if (Math.abs(d) <= maxDelta) {
         return target;
      }
      return current + Math.copySign(maxDelta, d);
   }
}
