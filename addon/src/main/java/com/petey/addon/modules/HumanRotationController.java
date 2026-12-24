package com.petey.addon.modules;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public final class HumanRotationController {
   private boolean active;
   private float currentYaw;
   private float currentPitch;
   private float rawYaw;
   private float rawPitch;
   private float yawVelocity;
   private float pitchVelocity;
   private float targetYaw;
   private float targetPitch;
   private float targetTolerance = 8.0F;
   private boolean hasTarget;
   private boolean urgent;
   private boolean saccading;
   private int saccadeTick;
   private int saccadeDuration;
   private float saccadeExponent;
   private float saccadeStartYaw;
   private float saccadeStartPitch;
   private float saccadeYawJitter;
   private float saccadePitchJitter;
   private float saccadeArcAmp;
   private float saccadeAnchorYaw;
   private float saccadeAnchorPitch;
   private boolean microCorrecting;
   private float microGain;
   private boolean reactionPending;
   private int reactionDelayTicks;
   private int settledTicks;

   public void activate(float var1, float var2) {
      this.currentYaw = this.rawYaw = this.targetYaw = var1;
      this.currentPitch = this.rawPitch = this.targetPitch = var2;
      this.yawVelocity = this.pitchVelocity = 0.0F;
      this.saccading = this.microCorrecting = this.reactionPending = this.hasTarget = this.urgent = false;
      this.settledTicks = 0;
      this.active = true;
   }

   public void deactivate() {
      this.active = false;
   }

   public void syncCurrent(float var1, float var2) {
      if (!this.active) {
         this.activate(var1, var2);
      } else {
         this.currentYaw = this.rawYaw = var1;
         this.currentPitch = this.rawPitch = var2;
         this.yawVelocity = this.pitchVelocity = 0.0F;
         this.saccading = this.microCorrecting = this.reactionPending = false;
         this.settledTicks = 0;
      }
   }

   public void snapTo(float var1, float var2) {
      this.syncCurrent(var1, var2);
      this.targetYaw = var1;
      this.targetPitch = var2;
      this.hasTarget = this.urgent = false;
   }

   public boolean isActive() {
      return this.active;
   }

   public float getTargetYaw() {
      return this.targetYaw;
   }

   public void tightenTolerance(float var1) {
      if (this.hasTarget) {
         this.targetTolerance = Math.min(this.targetTolerance, var1);
      }
   }

   public float getYaw() {
      return this.currentYaw;
   }

   public float getPitch() {
      return this.currentPitch;
   }

   public void setTarget(float var1, float var2, float var3) {
      this.targetYaw = var1;
      this.targetPitch = MathHelper.clamp(var2, -89.0F, 89.5F);
      this.targetTolerance = var3;
      this.hasTarget = true;
      this.urgent = false;
   }

   public boolean isMoving() {
      return !(!this.saccading && !this.microCorrecting && this.yawVelocity == 0.0F && this.pitchVelocity == 0.0F);
   }

   public boolean isSettledAt(float var1, float var2, float var3) {
      return (this.active
            && !this.isMoving()
            && this.settledTicks >= 1
            && Math.abs(MathHelper.wrapDegrees(var1 - this.currentYaw)) <= var3
            && Math.abs(MathHelper.clamp(var2, -89.0F, 89.5F) - this.currentPitch) <= var3);
   }

   public boolean tick(float var1) {
      if (!this.active) {
         return false;
      } else {
         ThreadLocalRandom var2 = ThreadLocalRandom.current();
         boolean var3 = this.hasTarget;
         int var4 = var3 && this.urgent ? 1 : 0;
         this.hasTarget = false;
         if (!var3) {
            this.urgent = false;
         }

         if (var4 != 0) {
            var1 *= 3.0F;
         }

         if (Math.abs(this.rawYaw - this.currentYaw) > 1.5F || Math.abs(this.rawPitch - this.currentPitch) > 1.5F) {
            this.rawYaw = this.currentYaw;
            this.rawPitch = this.currentPitch;
            this.yawVelocity = this.pitchVelocity = 0.0F;
         }

         float var5 = this.rawYaw;
         float var6 = this.rawPitch;
         boolean var7 = this.targetTolerance < 1.5F;
         if (this.saccading
            && var3
            && Math.hypot(MathHelper.wrapDegrees(this.targetYaw - this.saccadeAnchorYaw), this.targetPitch - this.saccadeAnchorPitch) > 12.0) {
            this.startSaccade(var2, var7, var4 != 0, var1);
         }

         if (this.saccading) {
            float var8 = this.targetYaw + this.saccadeYawJitter;
            float var9 = MathHelper.clamp(this.targetPitch + this.saccadePitchJitter, -89.9F, 89.9F);
            this.saccadeTick++;
            float var10 = Math.min(1.0F, (float)this.saccadeTick / this.saccadeDuration);
            float var11 = (float)Math.pow(var10, this.saccadeExponent);
            float var12 = var11 * var11 * var11 * (10.0F - 15.0F * var11 + 6.0F * var11 * var11);
            float var13 = MathHelper.wrapDegrees(var8 - this.saccadeStartYaw);
            float var14 = var9 - this.saccadeStartPitch;
            float var15 = Math.max(0.001F, (float)Math.hypot(var13, var14));
            float var16 = (float)Math.sin(Math.PI * var10) * this.saccadeArcAmp;
            var5 = this.saccadeStartYaw + var13 * var12 - var14 / var15 * var16;
            var6 = this.saccadeStartPitch + var14 * var12 + var13 / var15 * var16;
            this.yawVelocity = MathHelper.wrapDegrees(var5 - var5);
            this.pitchVelocity = var6 - var6;
            if (this.saccadeTick >= this.saccadeDuration) {
               this.saccading = false;
               this.microCorrecting = true;
               this.microGain = (var7 ? 0.3F : 0.16F) + var2.nextFloat() * 0.1F;
            }
         } else if (var3) {
            float var22 = MathHelper.wrapDegrees(this.targetYaw - var5);
            float var24 = this.targetPitch - var6;
            float var26 = (float)Math.hypot(var22, var24);
            float var28 = 0.0F;
            float var30 = 0.0F;
            if (var26 > (var7 ? 4.0F : 9.0F)) {
               if (!this.reactionPending) {
                  this.reactionPending = true;
                  this.reactionDelayTicks = var4 != 0 ? 0 : (var7 ? var2.nextInt(2) : var2.nextInt(3));
               }

               if (this.reactionDelayTicks > 0) {
                  this.reactionDelayTicks--;
               } else {
                  this.reactionPending = false;
                  this.startSaccade(var2, var7, var4 != 0, var1);
               }
            } else {
               this.reactionPending = false;
               if (!this.microCorrecting && var26 > this.targetTolerance) {
                  this.microCorrecting = true;
                  this.microGain = (var7 ? 0.3F : 0.16F) + var2.nextFloat() * 0.1F;
               }

               if (this.microCorrecting) {
                  if (var26 < Math.max(0.1F, this.targetTolerance * 0.3F)) {
                     this.microCorrecting = false;
                  } else {
                     var28 = var22 * this.microGain;
                     var30 = var24 * this.microGain;
                  }
               }
            }

            this.yawVelocity = this.yawVelocity + (var28 - this.yawVelocity) * 0.5F;
            this.pitchVelocity = this.pitchVelocity + (var30 - this.pitchVelocity) * 0.5F;
            if (Math.abs(this.yawVelocity) < 0.003F && Math.abs(this.pitchVelocity) < 0.003F) {
               this.yawVelocity = this.pitchVelocity = 0.0F;
            }

            var5 += this.yawVelocity;
            var6 += this.pitchVelocity;
         } else {
            this.microCorrecting = false;
            this.yawVelocity *= 0.5F;
            this.pitchVelocity *= 0.5F;
            if (Math.abs(this.yawVelocity) < 0.003F && Math.abs(this.pitchVelocity) < 0.003F) {
               this.yawVelocity = this.pitchVelocity = 0.0F;
            }

            var5 += this.yawVelocity;
            var6 += this.pitchVelocity;
         }

         float var23 = MathHelper.wrapDegrees(var5 - this.currentYaw);
         float var25 = var6 - this.currentPitch;
         float var27 = (float)Math.hypot(var23, var25);
         if (var27 > var1) {
            var5 = this.currentYaw + var23 / var27 * var1;
            var6 = this.currentPitch + var25 / var27 * var1;
         }

         var6 = MathHelper.clamp(var6, -90.0F, 90.0F);
         this.rawYaw = var5;
         this.rawPitch = var6;
         float[] var29 = quantizeGcd(var5, var6, this.currentYaw, this.currentPitch);
         boolean var31 = var29[0] != this.currentYaw || var29[1] != this.currentPitch;
         this.currentYaw = var29[0];
         this.currentPitch = var29[1];
         this.settledTicks = var31 ? 0 : this.settledTicks + 1;
         return var31;
      }
   }

   private void startSaccade(ThreadLocalRandom var1, boolean var2, boolean var3, float var4) {
      float var5 = MathHelper.wrapDegrees(this.targetYaw - this.currentYaw);
      float var6 = this.targetPitch - this.currentPitch;
      float var7 = (float)Math.hypot(var5, var6);
      float var8 = (3.0F + 1.6F * (float)Math.log1p(var7 / 8.0F)) * (0.9F + var1.nextFloat() * 0.4F);
      if (var3) {
         var8 *= 0.5F;
      }

      this.saccadeExponent = 0.82F + var1.nextFloat() * 0.42F;
      var8 = Math.max(var8, 1.875F * var7 / var4);
      this.saccadeDuration = MathHelper.clamp(Math.round(var8), 1, 26);
      this.saccadeTick = 0;
      this.saccadeStartYaw = this.currentYaw;
      this.saccadeStartPitch = this.currentPitch;
      float var9 = var2 ? 0.0F : Math.min(Math.min(1.0F, 0.1F + var7 * 0.015F), this.targetTolerance * 0.4F);
      this.saccadeYawJitter = (float)var1.nextGaussian() * var9;
      this.saccadePitchJitter = (float)var1.nextGaussian() * var9 * 0.6F;
      this.saccadeArcAmp = var7 * (var1.nextFloat() - 0.5F) * 0.04F;
      this.saccadeAnchorYaw = this.targetYaw;
      this.saccadeAnchorPitch = this.targetPitch;
      this.saccading = true;
      this.microCorrecting = false;
   }

   public static double getMouseGcd() {
      double var0 = (Double)MinecraftClient.getInstance().options.getMouseSensitivity().getValue() * 0.6 + 0.2;
      return var0 * var0 * var0 * 8.0 * 0.15;
   }

   public static float[] quantizeGcd(float var0, float var1, float var2, float var3) {
      double var4 = getMouseGcd();
      if (!(var4 > 0.0)) {
         return new float[]{var0, MathHelper.clamp(var1, -90.0F, 90.0F)};
      } else {
         float var6 = MathHelper.wrapDegrees(var0 - var2);
         float var7 = var1 - var3;
         var6 = (float)(Math.round(var6 / var4) * var4);
         var7 = (float)(Math.round(var7 / var4) * var4);
         return new float[]{var2 + var6, MathHelper.clamp(var3 + var7, -90.0F, 90.0F)};
      }
   }

   private static final float PRECISION_TOLERANCE = 0.6F;
   private static final float DEFAULT_TOLERANCE = 8.0F;
   private static final float FINE_ANGLE_THRESHOLD = 4.0F;
}
