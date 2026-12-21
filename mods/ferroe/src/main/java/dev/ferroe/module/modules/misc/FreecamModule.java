package dev.ferroe.module.modules.misc;

import dev.ferroe.FerroeClient;
import dev.ferroe.mixin.ClientInputAccessor;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.player.LocalPlayer;

public class FreecamModule extends Module {
   private static FreecamModule instance;
   public final SliderSetting speed = (SliderSetting)this.addSetting(new SliderSetting("Speed", "Camera fly speed scale (1–10)", 2.0, 1.0, 10.0, 1.0));
   /** Always on — not exposed in the GUI. */
   private static final boolean SMOOTHING = true;
   private static final boolean SHOW_OWN_BODY = true;
   private static final boolean SHOW_HANDS = true;
   private static final boolean BODY_FOLLOWS_KEYS = false;
   private static final float VERTICAL_MUL = 1.0F;
   public final SliderSetting freecamChunkDistance = (SliderSetting)this.addSetting(new SliderSetting("Render Distance", "Chunks to load around the camera", (double)12.0F, (double)2.0F, (double)32.0F, (double)1.0F));
   private double currentX;
   private double currentY;
   private double currentZ;
   private double prevX;
   private double prevY;
   private double prevZ;
   private float currentYaw;
   private float currentPitch;
   private float prevYaw;
   private float prevPitch;
   private double savedX;
   private double savedY;
   private double savedZ;
   private float savedYaw;
   private float savedPitch;
   private boolean savedAbilitiesFlying;
   private net.minecraft.client.CameraType perspectiveBeforeFreecam;
   private boolean switchedPerspectiveForBody;
   private net.minecraft.world.level.ChunkPos lastSyncedCamChunk;
   private int lastSyncedLoadDistance = Integer.MIN_VALUE;
   private boolean activationPending;
   private boolean active = false;
   private boolean latchedForward;
   private boolean latchedBack;
   private boolean latchedLeft;
   private boolean latchedRight;
   private boolean latchedJump;
   private boolean latchedSneak;
   private boolean latchedSprint;
   private int autopilotWarmupTicks;
   /** Session-only speed multiplier from scroll wheel — never written to config. */
   private float sessionSpeedMul = 1.0F;

   public FreecamModule() {
      super("Freecam", "Detached camera (WASD = fly). Body can keep walking; mining uses real aim.", Category.MISC);
      instance = this;
   }

   public static FreecamModule get() {
      return instance;
   }

   protected void onEnable() {
      this.activationPending = true;
      this.active = false;
   }

   protected void onDisable() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      this.clearMovementLatches();
      this.activationPending = false;
      this.active = false;
      this.sessionSpeedMul = 1.0F;
      if (this.switchedPerspectiveForBody) {
         try {
            mc.options.setCameraType(this.perspectiveBeforeFreecam);
         } catch (Throwable ignored) {
         }
         this.switchedPerspectiveForBody = false;
      }

      this.restoreViewOnlyClientState(mc);
      this.restoreVanillaChunkLoading(mc);
      if (mc.player != null) {
         mc.player.getAbilities().flying = this.savedAbilitiesFlying;
      }

   }

   /** Reset chunk-loading overrides and camera state when changing worlds or disconnecting. */
   public void resetForWorldChange(net.minecraft.client.Minecraft mc) {
      if (mc == null) {
         mc = net.minecraft.client.Minecraft.getInstance();
      }
      if (this.active) {
         this.restoreViewOnlyClientState(mc);
         this.restoreVanillaChunkLoading(mc);
      }
      this.active = false;
      this.lastSyncedCamChunk = null;
      this.lastSyncedLoadDistance = Integer.MIN_VALUE;
      this.clearMovementLatches();
      if (this.isEnabled()) {
         this.activationPending = true;
      }
   }

   public void tryCompleteActivation(net.minecraft.client.Minecraft mc) {
      if (this.isEnabled() && this.activationPending) {
         if (mc.player != null && mc.level != null) {
            this.savedX = mc.player.getX();
            this.savedY = mc.player.getY();
            this.savedZ = mc.player.getZ();
            this.savedYaw = mc.player.getYRot();
            this.savedPitch = mc.player.getXRot();
            this.currentX = this.prevX = this.savedX;
            this.currentY = this.prevY = this.savedY + (double)mc.player.getEyeHeight();
            this.currentZ = this.prevZ = this.savedZ;
            this.currentYaw = this.prevYaw = this.savedYaw;
            this.currentPitch = this.prevPitch = this.savedPitch;
            this.savedAbilitiesFlying = mc.player.getAbilities().flying;
            this.switchedPerspectiveForBody = false;
            // Third-person so the local player model is rendered; crosshair is forced on via GuiCrosshairMixin.
            if (SHOW_OWN_BODY) {
               this.perspectiveBeforeFreecam = mc.options.getCameraType();
               if (this.perspectiveBeforeFreecam.isFirstPerson()) {
                  try {
                     mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                     this.switchedPerspectiveForBody = true;
                  } catch (Throwable ignored) {
                     this.switchedPerspectiveForBody = false;
                  }
               }
            }

            this.activationPending = false;
            this.active = true;
            this.sessionSpeedMul = 1.0F;
            // Freeze the body on enable — do not latch / continue WASD or momentum.
            this.clearMovementLatches();
            this.autopilotWarmupTicks = 0;
            this.freezeBodyMotion(mc);
            this.lastSyncedCamChunk = null;
            this.lastSyncedLoadDistance = Integer.MIN_VALUE;
            this.applyViewOnlyClientState(mc);
            this.syncFreecamChunkLoading(mc);
            reapplyBodyInput(mc);
         }
      }
   }

   private void captureMovementLatches(net.minecraft.client.Minecraft mc) {
      net.minecraft.client.Options o = mc.options;
      net.minecraft.client.player.LocalPlayer player = mc.player;
      net.minecraft.world.entity.player.Input ki = player != null ? player.input.keyPresses : net.minecraft.world.entity.player.Input.EMPTY;
      this.latchedForward = o.keyUp.isDown() || ki.forward();
      this.latchedBack = o.keyDown.isDown() || ki.backward();
      this.latchedLeft = o.keyLeft.isDown() || ki.left();
      this.latchedRight = o.keyRight.isDown() || ki.right();
      this.latchedJump = o.keyJump.isDown() || ki.jump();
      this.latchedSneak = o.keyShift.isDown() || ki.shift() || player != null && player.isShiftKeyDown();
      this.latchedSprint = o.keySprint.isDown() || ki.sprint();
      this.mergeLatchFromAutoWalk();
      this.mergeLatchFromLivingSpeed(mc.player);
   }

   private void mergeLatchFromAutoWalk() {
      AutoWalkModule aw = FerroeClient.modules() != null ? FerroeClient.modules().autoWalk : null;
      if (aw != null && aw.isEnabled()) {
         this.latchedForward = true;
      }

   }

   public void mergeAutopilotFromCurrentState(net.minecraft.client.Minecraft mc) {
      if (mc.player != null) {
         this.mergeLatchFromAutoWalk();
         if (BODY_FOLLOWS_KEYS) {
            net.minecraft.client.Options o = mc.options;
            net.minecraft.world.entity.player.Input ki = mc.player.input.keyPresses;
            this.latchedForward |= o.keyUp.isDown() || ki.forward();
            this.latchedBack |= o.keyDown.isDown() || ki.backward();
            this.latchedLeft |= o.keyLeft.isDown() || ki.left();
            this.latchedRight |= o.keyRight.isDown() || ki.right();
            this.latchedJump |= o.keyJump.isDown() || ki.jump();
            this.latchedSneak |= o.keyShift.isDown() || ki.shift();
            this.latchedSprint |= o.keySprint.isDown() || ki.sprint();
         } else {
            this.latchedSneak |= mc.player.isShiftKeyDown();
         }

         this.mergeLatchFromLivingSpeed(mc.player);
         this.mergeVelocityIntoLatch(mc.player);
      }
   }

   private void mergeLatchFromLivingSpeed(net.minecraft.client.player.LocalPlayer player) {
      if (player != null) {
         float fs = player.zza;
         float ss = player.xxa;
         if (fs > 0.015F) {
            this.latchedForward = true;
         }

         if (fs < -0.015F) {
            this.latchedBack = true;
         }

         if (ss > 0.015F) {
            this.latchedLeft = true;
         }

         if (ss < -0.015F) {
            this.latchedRight = true;
         }

      }
   }

   private void mergeVelocityIntoLatch(net.minecraft.client.player.LocalPlayer player) {
      net.minecraft.world.phys.Vec3 vel = player.getDeltaMovement();
      double vx = vel.x;
      double vz = vel.z;
      if (!(vx * vx + vz * vz < 1.0E-10)) {
         net.minecraft.world.phys.Vec3 flatLook = flatLook(player.getYRot());
         double dot = vx * flatLook.x + vz * flatLook.z;
         double perp = vx * -flatLook.z + vz * flatLook.x;
         if (Math.abs(dot) >= Math.abs(perp)) {
            if (dot > 0.008) {
               this.latchedForward = true;
            } else if (dot < -0.008) {
               this.latchedBack = true;
            }
         } else if (perp > 0.008) {
            this.latchedLeft = true;
         } else if (perp < -0.008) {
            this.latchedRight = true;
         }

      }
   }

   private void maybeLatchWalkFromVelocity(net.minecraft.client.Minecraft mc) {
      if (mc.player != null) {
         if (!this.latchedForward && !this.latchedBack && !this.latchedLeft && !this.latchedRight) {
            net.minecraft.world.phys.Vec3 vel = mc.player.getDeltaMovement();
            double vx = vel.x;
            double vz = vel.z;
            if (!(vx * vx + vz * vz < 1.0E-8)) {
               net.minecraft.world.phys.Vec3 flatLook = flatLook(mc.player.getYRot());
               double dot = vx * flatLook.x + vz * flatLook.z;
               double perp = vx * -flatLook.z + vz * flatLook.x;
               if (Math.abs(dot) > Math.abs(perp)) {
                  if (dot > 0.008) {
                     this.latchedForward = true;
                  } else if (dot < -0.008) {
                     this.latchedBack = true;
                  }
               } else if (perp > 0.008) {
                  this.latchedLeft = true;
               } else if (perp < -0.008) {
                  this.latchedRight = true;
               }

            }
         }
      }
   }

   private static net.minecraft.world.phys.Vec3 flatLook(float yawDeg) {
      double yawRad = Math.toRadians((double)yawDeg);
      return new net.minecraft.world.phys.Vec3(-Math.sin(yawRad), (double)0.0F, Math.cos(yawRad));
   }

   private void clearMovementLatches() {
      this.latchedForward = this.latchedBack = this.latchedLeft = this.latchedRight = false;
      this.latchedJump = this.latchedSneak = this.latchedSprint = false;
      this.autopilotWarmupTicks = 0;
   }

   /** Stops physical body locomotion when freecam starts (camera can still fly). */
   private void freezeBodyMotion(net.minecraft.client.Minecraft mc) {
      net.minecraft.client.player.LocalPlayer player = mc.player;
      if (player == null) {
         return;
      }
      net.minecraft.world.phys.Vec3 vel = player.getDeltaMovement();
      player.setDeltaMovement(0.0, vel.y, 0.0);
      player.xxa = 0.0F;
      player.zza = 0.0F;
      player.input.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
      ((ClientInputAccessor)player.input).FerroeClient$setMoveVector(net.minecraft.world.phys.Vec2.ZERO);
      player.setShiftKeyDown(false);
      player.setSprinting(false);
   }

   public void onTick() {
      net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
      if (this.isEnabled()) {
         this.tryCompleteActivation(client);
         if (this.active && client.player != null) {
            if (this.cameraStaleForWorld(client.player)) {
               this.resetForWorldChange(client);
               this.tryCompleteActivation(client);
               if (!this.active) {
                  return;
               }
            }

            if (this.autopilotWarmupTicks > 0) {
               --this.autopilotWarmupTicks;
               this.mergeAutopilotFromCurrentState(client);
            }

            this.prevX = this.currentX;
            this.prevY = this.currentY;
            this.prevZ = this.currentZ;
            this.prevYaw = this.currentYaw;
            this.prevPitch = this.currentPitch;
            float spd = this.effectiveSpeed();
            float vMul = VERTICAL_MUL;
            float moveFactor = SMOOTHING ? 0.5F : 1.0F;
            net.minecraft.client.Options o = client.options;
            if (o.keySprint.isDown()) {
               spd *= 1.32F; // slight boost while sprint is held
            }
            double forward = (double)0.0F;
            double strafe = (double)0.0F;
            double vertical = (double)0.0F;
            if (o.keyUp.isDown()) {
               ++forward;
            }

            if (o.keyDown.isDown()) {
               --forward;
            }

            if (o.keyLeft.isDown()) {
               ++strafe;
            }

            if (o.keyRight.isDown()) {
               --strafe;
            }

            if (o.keyJump.isDown()) {
               ++vertical;
            }

            if (o.keyShift.isDown()) {
               --vertical;
            }

            // Keep creative flight if it was on — never force-drop flying while freecam is active.
            // Space is used for camera vertical move; restore flight so double-tap/jump logic can't strand you.
            net.minecraft.client.player.LocalPlayer p = client.player;
            if (this.savedAbilitiesFlying && p.getAbilities().mayfly) {
               p.getAbilities().flying = true;
            }

            double yawRad = Math.toRadians((double)this.currentYaw);
            double mx = -Math.sin(yawRad) * forward * (double)spd + Math.cos(yawRad) * strafe * (double)spd;
            double mz = Math.cos(yawRad) * forward * (double)spd + Math.sin(yawRad) * strafe * (double)spd;
            double my = vertical * (double)spd * (double)vMul;
            this.currentX += mx * (double)moveFactor;
            this.currentY += my * (double)moveFactor;
            this.currentZ += mz * (double)moveFactor;
            this.syncFreecamChunkLoading(client);
         }
      }
   }

   public static void reapplyBodyInput(net.minecraft.client.Minecraft client) {
      FreecamModule f = instance;
      if (f != null && f.isActive() && client.player != null) {
         net.minecraft.client.player.LocalPlayer player = client.player;
         net.minecraft.client.Options o = client.options;
         boolean mergePhysical = BODY_FOLLOWS_KEYS;
         boolean fwd = f.latchedForward || mergePhysical && o.keyUp.isDown();
         boolean back = f.latchedBack || mergePhysical && o.keyDown.isDown();
         boolean left = f.latchedLeft || mergePhysical && o.keyLeft.isDown();
         boolean right = f.latchedRight || mergePhysical && o.keyRight.isDown();
         boolean jump = f.latchedJump;
         boolean sneak = f.latchedSneak || mergePhysical && o.keyShift.isDown();
         boolean sprint = f.latchedSprint || mergePhysical && o.keySprint.isDown();
         if (mergePhysical) {
            if (o.keyDown.isDown()) {
               f.latchedForward = false;
            }

            if (o.keyUp.isDown()) {
               f.latchedBack = false;
            }

            if (o.keyRight.isDown()) {
               f.latchedLeft = false;
            }

            if (o.keyLeft.isDown()) {
               f.latchedRight = false;
            }
         }

         player.input.keyPresses = new net.minecraft.world.entity.player.Input(fwd, back, left, right, jump, sneak, sprint);
         float sx = (left ? 1.0F : 0.0F) - (right ? 1.0F : 0.0F);
         float sz = (fwd ? 1.0F : 0.0F) - (back ? 1.0F : 0.0F);
         net.minecraft.world.phys.Vec2 moveVector = (new net.minecraft.world.phys.Vec2(sx, sz)).normalized();
         ((ClientInputAccessor)player.input).FerroeClient$setMoveVector(moveVector);
         player.setShiftKeyDown(sneak);
      }
   }

   public boolean hasLatchedLocomotion() {
      return this.latchedForward || this.latchedBack || this.latchedLeft || this.latchedRight || this.latchedJump || this.latchedSneak;
   }

   private boolean cameraStaleForWorld(net.minecraft.client.player.LocalPlayer player) {
      double dx = this.currentX - player.getX();
      double dz = this.currentZ - player.getZ();
      return dx * dx + dz * dz > 1.0E8;
   }

   /** Re-apply camera chunk center/radius after the server tries to lock it to the body. */
   public void reapplyChunkLoading(net.minecraft.client.Minecraft client) {
      this.syncFreecamChunkLoading(client);
   }

   private void syncFreecamChunkLoading(net.minecraft.client.Minecraft client) {
      if (this.active && client.level != null && client.player != null) {
         net.minecraft.client.multiplayer.ClientChunkCache ccm = client.level.getChunkSource();
         net.minecraft.world.level.ChunkPos bodyChunk = client.player.chunkPosition();
         net.minecraft.world.level.ChunkPos camChunk = new net.minecraft.world.level.ChunkPos((int)Math.floor(this.currentX) >> 4, (int)Math.floor(this.currentZ) >> 4);
         int spread = Math.max(Math.abs(camChunk.x - bodyChunk.x), Math.abs(camChunk.z - bodyChunk.z));
         int userDist = Math.min(32, Math.max(2, Math.round(this.freecamChunkDistance.getFloat())));
         int vanillaDist = client.options.getEffectiveRenderDistance();
         int dist = Math.min(32, Math.max(vanillaDist, Math.max(userDist, spread + userDist)));
         if (dist != this.lastSyncedLoadDistance) {
            ccm.updateViewRadius(dist);
            this.lastSyncedLoadDistance = dist;
         }

         if (this.lastSyncedCamChunk == null || camChunk.x != this.lastSyncedCamChunk.x || camChunk.z != this.lastSyncedCamChunk.z) {
            ccm.updateViewCenter(camChunk.x, camChunk.z);
            this.lastSyncedCamChunk = camChunk;
            if (client.levelRenderer != null) {
               client.levelRenderer.needsUpdate();
            }
         }

      }
   }

   private void restoreVanillaChunkLoading(net.minecraft.client.Minecraft client) {
      this.lastSyncedCamChunk = null;
      this.lastSyncedLoadDistance = Integer.MIN_VALUE;
      if (client.level != null) {
         net.minecraft.client.multiplayer.ClientChunkCache ccm = client.level.getChunkSource();
         if (client.player != null) {
            net.minecraft.world.level.ChunkPos p = client.player.chunkPosition();
            ccm.updateViewCenter(p.x, p.z);
         }

         ccm.updateViewRadius(client.options.getEffectiveRenderDistance());
         if (client.levelRenderer != null) {
            client.levelRenderer.needsUpdate();
         }

      }
   }

   private void applyViewOnlyClientState(net.minecraft.client.Minecraft mc) {
      // Off while the camera is detached, so sections behind you stay drawn
      // instead of breaking apart. Nothing to restore here: the client tick sets
      // it back to true as soon as freecam is no longer active.
      mc.smartCull = false;
   }

   private void restoreViewOnlyClientState(net.minecraft.client.Minecraft mc) {
      if (mc.gameMode != null) {
         mc.gameMode.stopDestroyBlock();
      }

   }

   public boolean isActive() {
      return this.isEnabled() && this.active;
   }

   /** Config speed × session scroll multiplier (scroll never writes the Speed setting). */
   public float effectiveSpeed() {
      return this.speed.getFloat() * this.sessionSpeedMul;
   }

   public float sessionSpeedMul() {
      return this.sessionSpeedMul;
   }

   /** Adjust freecam fly speed via scroll; does not change the saved Speed setting. */
   public void onScrollSpeed(double yOffset) {
      if (yOffset == 0.0) {
         return;
      }
      float factor = yOffset > 0.0 ? 1.15F : 1.0F / 1.15F;
      this.sessionSpeedMul = Math.clamp(this.sessionSpeedMul * factor, 0.12F, 10.0F);
   }

   public boolean isShowPlayerModel() {
      return SHOW_OWN_BODY;
   }

   public boolean isShowHands() {
      return SHOW_HANDS;
   }

   public boolean renderHands() {
      return !this.isActive() || this.isShowHands();
   }

   public boolean wasHoldingSneak() {
      return this.latchedSneak;
   }

   /** Body autopilot for automation modules (Freecam-compatible). */
   public void setAutopilotLatches(boolean forward, boolean back, boolean left, boolean right,
         boolean jump, boolean sneak, boolean sprint) {
      this.latchedForward = forward;
      this.latchedBack = back;
      this.latchedLeft = left;
      this.latchedRight = right;
      this.latchedJump = jump;
      this.latchedSneak = sneak;
      this.latchedSprint = sprint;
   }

   public void clearAutopilot() {
      this.clearMovementLatches();
   }

   public double getInterpolatedX(float tickDelta) {
      return net.minecraft.util.Mth.lerp((double)tickDelta, this.prevX, this.currentX);
   }

   public double getInterpolatedY(float tickDelta) {
      return net.minecraft.util.Mth.lerp((double)tickDelta, this.prevY, this.currentY);
   }

   public double getInterpolatedZ(float tickDelta) {
      return net.minecraft.util.Mth.lerp((double)tickDelta, this.prevZ, this.currentZ);
   }

   public float getInterpolatedYaw(float tickDelta) {
      return net.minecraft.util.Mth.lerp(tickDelta, this.prevYaw, this.currentYaw);
   }

   public float getInterpolatedPitch(float tickDelta) {
      return net.minecraft.util.Mth.lerp(tickDelta, this.prevPitch, this.currentPitch);
   }

   public net.minecraft.world.phys.Vec3 getInterpolatedPos(float tickDelta) {
      return new net.minecraft.world.phys.Vec3(this.getInterpolatedX(tickDelta), this.getInterpolatedY(tickDelta), this.getInterpolatedZ(tickDelta));
   }

   public void setRotation(float yaw, float pitch) {
      this.currentYaw = yaw;
      this.currentPitch = net.minecraft.util.Mth.clamp(pitch, -90.0F, 90.0F);
   }

   public float getCurrentYaw() {
      return this.currentYaw;
   }

   public float getCurrentPitch() {
      return this.currentPitch;
   }
}
