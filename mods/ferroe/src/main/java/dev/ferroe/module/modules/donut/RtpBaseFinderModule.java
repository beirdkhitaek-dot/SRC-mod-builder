package dev.ferroe.module.modules.donut;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.modules.donut.dig.BaseFinderDisconnect;
import dev.ferroe.module.modules.donut.dig.BaseFinderMining;
import dev.ferroe.module.modules.donut.dig.BaseFinderMovement;
import dev.ferroe.module.modules.donut.dig.BaseFinderReconnect;
import dev.ferroe.module.modules.donut.dig.BaseFinderRotation;
import dev.ferroe.module.modules.donut.dig.BaseFinderStorageScan;
import dev.ferroe.module.modules.donut.dig.DonutRtpHelper;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * RTP across Donut regions, dig to a Y level, scan filled storage slots nearby,
 * and disconnect when a base threshold is met.
 */
public class RtpBaseFinderModule extends Module {
   private static final int STUCK_TRY_TICKS = 40;
   private static final int STUCK_TRIES_BEFORE_REJOIN = 5;

   public final ModeSetting region = addSetting(new ModeSetting(
         "Region", "Donut RTP region (/rtp east, west, eu central, etc.)", "East", DonutRtpHelper.regionLabels()));
   public final SliderSetting minStorage = addSetting(new SliderSetting(
         "Min Storage", "Filled container slots needed to trigger disconnect", 12.0, 1.0, 500.0, 1.0));
   public final SliderSetting digY = addSetting(new SliderSetting(
         "Dig Y", "Underground Y level to mine down to before scanning", -20.0, -60.0, 60.0, 1.0));
   public final SliderSetting scanRange = addSetting(new SliderSetting(
         "Scan Range", "Horizontal block radius for storage scan", 48.0, 16.0, 128.0, 4.0, "m"));
   public final SliderSetting rotationSpeed = addSetting(new SliderSetting(
         "Rotation Speed", "Soft look ease while digging", 6.0, 2.0, 16.0, 1.0));
   public final SliderSetting rtpDelay = addSetting(new SliderSetting(
         "RTP Delay", "Ticks to wait between RTP attempts", 40.0, 10.0, 200.0, 5.0));
   public final BooleanSetting autoCrouchWater = addSetting(new BooleanSetting(
         "Crouch In Water", "Hold sneak while in water during dig/scan", true));

   private enum State {
      RTP,
      DIG,
      SCAN,
      COOLDOWN,
      REJOIN
   }

   private final DonutRtpHelper rtp = new DonutRtpHelper();
   private final BaseFinderReconnect rejoin = new BaseFinderReconnect();
   private State state = State.RTP;
   private int tick;
   private int scanWait;
   private int cooldown;
   private float digYaw;
   private int stuckTryTicks;
   private int stuckTries;
   private int progressFloorY = Integer.MIN_VALUE;
   private BlockPos progressBelow;

   public RtpBaseFinderModule() {
      super("RTP Base Finder", "RTP + dig down + scan storage — disconnects on base find", Category.DONUT);
   }

   @Override
   protected void onEnable() {
      reset();
      rtp.begin(DonutRtpHelper.regionIndexFromLabel(region.get()));
   }

   @Override
   protected void onDisable() {
      release(Minecraft.getInstance());
      rtp.cancel();
      rejoin.cancel();
      BaseFinderRotation.reset();
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null) {
         return;
      }

      if (state == State.REJOIN) {
         release(mc);
         if (rejoin.tick(mc)) {
            // Back on the same server — keep digging, module stays enabled.
            state = State.DIG;
            tick = 0;
            stuckTryTicks = 0;
            stuckTries = 0;
            progressFloorY = Integer.MIN_VALUE;
            progressBelow = null;
            if (mc.player != null) {
               digYaw = mc.player.getYRot();
            }
            FerroeClient.notifications().pushInfo("RTP Base Finder · rejoined, continuing dig");
         }
         return;
      }

      LocalPlayer player = mc.player;
      if (player == null || mc.level == null) {
         release(mc);
         return;
      }
      if (mc.screen != null) {
         release(mc);
         return;
      }

      RegionMapModule map = FerroeClient.modules() != null ? FerroeClient.modules().regionMap : null;
      int targetRegion = DonutRtpHelper.regionIndexFromLabel(region.get());
      int targetY = digY.getInt();
      boolean crouchWater = autoCrouchWater.get() && BaseFinderMovement.touchingWater(mc, player);

      switch (state) {
         case RTP -> {
            BaseFinderMovement.release(mc);
            BaseFinderMining.stopMining(mc);
            if (rtp.phase() == DonutRtpHelper.Phase.IDLE) {
               rtp.begin(targetRegion);
            }
            boolean busy = rtp.tick(mc);
            if (!busy && rtp.phase() == DonutRtpHelper.Phase.DONE) {
               if (map != null && !rtp.verifyRegion(map, targetRegion)) {
                  cooldown = rtpDelay.getInt();
                  state = State.COOLDOWN;
               } else {
                  beginDig(player);
               }
               rtp.cancel();
            } else if (rtp.phase() == DonutRtpHelper.Phase.FAILED) {
               cooldown = rtpDelay.getInt();
               state = State.COOLDOWN;
               rtp.cancel();
            }
         }
         case DIG -> {
            if (!BaseFinderMining.hasPickaxeInHotbar(mc)) {
               FerroeClient.notifications().pushModuleAlert("RTP Base Finder · need a pickaxe");
               toggle();
               return;
            }
            if (DonutRtpHelper.bedrockBelow(player, mc.level)) {
               cooldown = rtpDelay.getInt();
               state = State.COOLDOWN;
               BaseFinderMining.stopMining(mc);
               return;
            }
            if (player.getY() <= targetY + 0.5) {
               BaseFinderMining.stopMining(mc);
               BaseFinderRotation.reset();
               state = State.SCAN;
               scanWait = 0;
               stuckTryTicks = 0;
               stuckTries = 0;
               return;
            }

            trackDigProgress(player);
            if (stuckTries >= STUCK_TRIES_BEFORE_REJOIN) {
               startRejoin(mc, "RTP Base Finder · stuck mining, rejoining");
               return;
            }

            BaseFinderMining.digDownStep(mc, targetY, rotationSpeed.getFloat(), digYaw);
            BaseFinderMovement.apply(mc, new BaseFinderMovement.Locomotion(false, false, false, false, false,
                  crouchWater, false));
         }
         case SCAN -> {
            BaseFinderMining.stopMining(mc);
            if (crouchWater) {
               BaseFinderMovement.apply(mc, new BaseFinderMovement.Locomotion(false, false, false, false, false,
                     true, false));
            } else {
               BaseFinderMovement.release(mc);
            }
            // Chunk-based scan — every 10 ticks is enough; former volume scan caused huge lag at dig Y.
            if (++scanWait % 10 != 0) {
               return;
            }
            int slots = BaseFinderStorageScan.countFilledSlots(
                  mc.level, player.blockPosition(), scanRange.getInt(), Math.min(32, scanRange.getInt() / 2));
            if (slots >= minStorage.getInt()) {
               BaseFinderDisconnect.foundBase(mc, "RTP Base Finder", slots, player.getX(), player.getY(), player.getZ());
               toggle();
               return;
            }
            if (scanWait > 100) {
               cooldown = rtpDelay.getInt();
               state = State.COOLDOWN;
               scanWait = 0;
            }
         }
         case COOLDOWN -> {
            release(mc);
            if (--cooldown <= 0) {
               state = State.RTP;
               rtp.begin(DonutRtpHelper.regionIndexFromLabel(region.get()));
            }
         }
         case REJOIN -> {
            // handled above
         }
      }
   }

   private void beginDig(LocalPlayer player) {
      state = State.DIG;
      tick = 0;
      digYaw = player.getYRot();
      stuckTryTicks = 0;
      stuckTries = 0;
      progressFloorY = (int) Math.floor(player.getY());
      progressBelow = player.blockPosition().below().immutable();
   }

   private void trackDigProgress(LocalPlayer player) {
      int floorY = (int) Math.floor(player.getY());
      BlockPos below = player.blockPosition().below();
      if (progressFloorY == Integer.MIN_VALUE) {
         progressFloorY = floorY;
         progressBelow = below.immutable();
         stuckTryTicks = 0;
         return;
      }
      // Went down at least one block — reset stuck counters.
      if (floorY < progressFloorY || (progressBelow != null && !below.equals(progressBelow)
            && player.onGround())) {
         progressFloorY = floorY;
         progressBelow = below.immutable();
         stuckTryTicks = 0;
         stuckTries = 0;
         return;
      }
      // Only count tries while actually swinging straight down.
      if (!BaseFinderMining.isLookingStraightDown(player)) {
         return;
      }
      if (++stuckTryTicks < STUCK_TRY_TICKS) {
         return;
      }
      stuckTryTicks = 0;
      stuckTries++;
      FerroeClient.notifications().pushInfo(
            "RTP Base Finder · dig stuck try " + stuckTries + "/" + STUCK_TRIES_BEFORE_REJOIN);
   }

   private void startRejoin(Minecraft mc, String reason) {
      release(mc);
      rejoin.begin(mc, reason);
      if (!rejoin.active()) {
         FerroeClient.notifications().pushModuleAlert("RTP Base Finder · couldn't rejoin (no server)");
         cooldown = rtpDelay.getInt();
         state = State.COOLDOWN;
         stuckTries = 0;
         stuckTryTicks = 0;
         return;
      }
      state = State.REJOIN;
      stuckTries = 0;
      stuckTryTicks = 0;
      FerroeClient.notifications().pushModuleAlert(reason);
   }

   private void reset() {
      state = State.RTP;
      tick = 0;
      scanWait = 0;
      cooldown = 0;
      stuckTryTicks = 0;
      stuckTries = 0;
      progressFloorY = Integer.MIN_VALUE;
      progressBelow = null;
      rejoin.cancel();
   }

   private void release(Minecraft mc) {
      BaseFinderMovement.release(mc);
      BaseFinderMining.stopMining(mc);
   }
}
