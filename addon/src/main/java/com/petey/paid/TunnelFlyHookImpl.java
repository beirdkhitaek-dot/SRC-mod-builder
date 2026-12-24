package com.petey.paid;

import com.petey.addon.hook.TunnelFlyHook;
import com.petey.addon.modules.ElytraWallBrake;
import com.petey.addon.modules.TunnelFlyModule;
import java.util.function.BiConsumer;
import net.minecraft.client.network.ClientPlayerEntity;

final class TunnelFlyHookImpl implements TunnelFlyHook {
   public boolean running() {
      return TunnelFlyModule.isRunning();
   }

   public boolean drivesInput() {
      return TunnelFlyModule.drivesInput();
   }

   public boolean drivesMining() {
      return TunnelFlyModule.drivesMining();
   }

   public boolean bounceDriven() {
      return TunnelFlyModule.isBounceDriven();
   }

   public void walkKeys() {
      TunnelFlyModule.updateWalkKeys();
   }

   public void beforeMovement(ClientPlayerEntity var1) {
      TunnelFlyModule.applyPreMovementLook(var1);
   }

   public void wallBrakeBeforeMovement(ClientPlayerEntity var1) {
      ElytraWallBrake.tick(var1);
   }

   public float bounceAim() {
      return TunnelFlyModule.getBounceTargetYaw();
   }

   public float droneLook(float var1) {
      return TunnelFlyModule.computeDroneLookYaw(var1);
   }

   public float[] gridFrom(float var1, float var2, float var3, float var4) {
      return TunnelFlyModule.computeGridRotationFrom(var1, var2, var3, var4);
   }

   public boolean fastReopen() {
      return TunnelFlyModule.isFastReopenEnabled();
   }

   public boolean isBounceCoastingOrRecovering() {
      return TunnelFlyModule.isBounceCoastingOrPaused();
   }

   public boolean hopSteps() {
      return TunnelFlyModule.isHopStepsEnabled();
   }

   public boolean lowBounce() {
      return TunnelFlyModule.isLowBounceEnabled();
   }

   public float[] computeBounceLook(ClientPlayerEntity var1, float var2, float var3) {
      return TunnelFlyModule.computeHumanLookAngles(var1, var2, var3);
   }

   public String currentStateName() {
      return TunnelFlyModule.getStateName();
   }

   public void setBlockDugCallback(BiConsumer var1) {
      TunnelFlyModule.onBlockDugCallback = var1;
   }

   public float lastBlockBreakingDelta() {
      return TunnelFlyModule.lastDigDelta;
   }

   public int lastDigTicks() {
      return TunnelFlyModule.lastDigTicks;
   }

   public String lastDugBlockId() {
      return TunnelFlyModule.lastDugBlockId;
   }

   public void setIgnoreSpeedCap(boolean var1) {
      TunnelFlyModule.elyBounceActive = var1;
   }

   public void setSkipTotemClosePacket(boolean var1) {
      TunnelFlyModule.elyBounceGuiPause = var1;
   }

   public void setSuppressAutoRecovery(boolean var1) {
      TunnelFlyModule.elyBounceBlockActions = var1;
   }

   public void resetTrackedState() {
      TunnelFlyModule.resetSessionCaches();
   }

   public int getWallBrakeHoldTicks() {
      return ElytraWallBrake.pausedTicks;
   }

   public int getWallBrakeTriggers() {
      return ElytraWallBrake.stopCount;
   }

   public void resetWallBrakeCounters() {
      ElytraWallBrake.stopCount = 0;
      ElytraWallBrake.pausedTicks = 0;
   }
}
