package dev.ferroe.module.modules.donut;

import dev.ferroe.module.modules.donut.dig.BaseFinderDisconnect;
import dev.ferroe.module.modules.donut.dig.BaseFinderMining;
import dev.ferroe.module.modules.donut.dig.BaseFinderMovement;
import dev.ferroe.module.modules.donut.dig.BaseFinderRotation;
import dev.ferroe.module.modules.donut.dig.BaseFinderStorageScan;
import dev.ferroe.module.modules.donut.dig.TunnelBoreSize;
import dev.ferroe.module.modules.donut.dig.TunnelHeading;
import dev.ferroe.module.modules.donut.dig.TunnelPathfinder;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Mines a tunnel along where you were looking when enabled (snapped to 8-way),
 * scans storage slots, and disconnects when a base is found.
 */
public class TunnelBaseFinderModule extends Module {
   public final ModeSetting boreSize = addSetting(new ModeSetting(
         "Bore Size", "1x1 standing bore or 2x1 walkable tunnel", "1x1", "1x1", "2x1"));
   public final SliderSetting minStorage = addSetting(new SliderSetting(
         "Min Storage", "Filled container slots needed to trigger disconnect", 12.0, 1.0, 500.0, 1.0));
   public final SliderSetting scanRange = addSetting(new SliderSetting(
         "Scan Range", "Horizontal block radius for storage scan", 48.0, 16.0, 128.0, 4.0, "m"));
   public final SliderSetting rotationSpeed = addSetting(new SliderSetting(
         "Rotation Speed", "Soft look ease while mining", 6.0, 2.0, 16.0, 1.0));
   public final SliderSetting pathLineLength = addSetting(new SliderSetting(
         "Path Line", "World-space length of the direction guide line", 64.0, 16.0, 256.0, 8.0, "m"));
   public final BooleanSetting showPathLine = addSetting(new BooleanSetting(
         "Show Path Line", "Draw a line showing the tunnel heading", true));

   private TunnelHeading heading;
   private Vec3 pathOrigin = Vec3.ZERO;
   private int scanTick;

   public TunnelBaseFinderModule() {
      super("Tunnel Base Finder", "Auto-mine a tunnel, scan storage, disconnect on find", Category.DONUT);
   }

   @Override
   protected void onEnable() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         heading = TunnelHeading.fromLookYaw(player.getYRot());
         pathOrigin = player.position();
      }
      scanTick = 0;
   }

   @Override
   protected void onDisable() {
      release(Minecraft.getInstance());
      heading = null;
      pathOrigin = Vec3.ZERO;
      BaseFinderRotation.reset();
   }

   @Override
   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null || mc.screen != null) {
         release(mc);
         return;
      }

      if (!BaseFinderMining.hasPickaxeInHotbar(mc)) {
         toggle();
         return;
      }

      if (heading == null) {
         heading = TunnelHeading.fromLookYaw(player.getYRot());
         pathOrigin = player.position();
      }

      if (++scanTick % 5 == 0) {
         int slots = BaseFinderStorageScan.countFilledSlots(
               mc.level, player.blockPosition(), scanRange.getInt(), scanRange.getInt() / 2);
         if (slots >= minStorage.getInt()) {
            BaseFinderDisconnect.foundBase(mc, "Tunnel Base Finder", slots, player.getX(), player.getY(), player.getZ());
            toggle();
            return;
         }
      }

      TunnelPathfinder.Plan plan = TunnelPathfinder.plan(
            mc, heading, TunnelBoreSize.fromMode(boreSize.get()), rotationSpeed.getFloat());

      if (plan.holdMine()) {
         BaseFinderMining.holdAttack(mc);
      } else {
         BaseFinderMining.stopMining(mc);
      }

      BaseFinderMovement.Locomotion loc = plan.locomotion();
      if (loc != null && loc != BaseFinderMovement.Locomotion.NONE) {
         BaseFinderMovement.apply(mc, loc);
      } else {
         BaseFinderMovement.release(mc);
      }
   }

   public boolean shouldRenderPath() {
      return isEnabled() && showPathLine.get() && heading != null;
   }

   public Vec3 pathOrigin() {
      return pathOrigin;
   }

   public Vec3 pathEnd() {
      if (heading == null) {
         return pathOrigin;
      }
      double len = pathLineLength.get();
      return pathOrigin.add(heading.forwardX() * len, 0.0, heading.forwardZ() * len);
   }

   public int pathColor() {
      return 0xFF9F6BFF;
   }

   private void release(Minecraft mc) {
      BaseFinderMovement.release(mc);
      BaseFinderMining.stopMining(mc);
   }
}
