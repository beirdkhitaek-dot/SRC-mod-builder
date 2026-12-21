package dev.ferroe.module.modules.donut.dig;

import dev.ferroe.module.modules.donut.RegionMapModule;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * DonutSMP RTP automation: {@code /rtp east}, {@code /rtp eu central}, etc.
 * Verifies landing region via {@link RegionMapModule} grid mapping.
 */
public final class DonutRtpHelper {
   public enum Phase {
      IDLE,
      SEND,
      WAIT_TELEPORT,
      DONE,
      FAILED
   }

   /** Display labels for the region mode setting (index matches {@link #REGION_COMMANDS}). */
   private static final String[] REGION_LABELS = {
         "EU Central", "EU West", "East", "West", "Asia", "Oceania"
   };

   /** Command suffix after {@code /rtp}. */
   private static final String[] REGION_COMMANDS = {
         "eu central", "eu west", "east", "west", "asia", "oceania"
   };

   private Phase phase = Phase.IDLE;
   private int tick;
   private int regionType = -1;
   private double lastX;
   private double lastZ;
   private int waitTicks;

   public Phase phase() {
      return phase;
   }

   public void begin(int regionTypeIndex) {
      this.regionType = Math.clamp(regionTypeIndex, 0, REGION_COMMANDS.length - 1);
      this.phase = Phase.SEND;
      this.tick = 0;
      this.waitTicks = 0;
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         this.lastX = player.getX();
         this.lastZ = player.getZ();
      }
   }

   public void cancel() {
      phase = Phase.IDLE;
      tick = 0;
      waitTicks = 0;
   }

   /** @return true while RTP sequence is running */
   public boolean tick(Minecraft mc) {
      if (phase == Phase.IDLE || phase == Phase.DONE || phase == Phase.FAILED) {
         return false;
      }
      ++tick;
      LocalPlayer player = mc.player;
      ClientLevel level = mc.level;
      if (player == null || level == null || player.connection == null) {
         phase = Phase.FAILED;
         return false;
      }

      switch (phase) {
         case SEND -> {
            player.connection.sendCommand("rtp " + REGION_COMMANDS[regionType]);
            phase = Phase.WAIT_TELEPORT;
            tick = 0;
            waitTicks = 0;
         }
         case WAIT_TELEPORT -> {
            ++waitTicks;
            double dx = player.getX() - lastX;
            double dz = player.getZ() - lastZ;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 200.0 || waitTicks > 200) {
               phase = Phase.DONE;
               return false;
            }
         }
         default -> {
         }
      }
      return true;
   }

   public boolean verifyRegion(RegionMapModule regionMap, int expectedType) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || regionMap == null) {
         return false;
      }
      int type = regionMap.regionTypeAtWorld(player.getX(), player.getZ());
      return type == expectedType;
   }

   public static int regionIndexFromLabel(String label) {
      if (label == null) {
         return 2;
      }
      String normalized = label.trim().toUpperCase(Locale.ROOT);
      for (int i = 0; i < REGION_LABELS.length; ++i) {
         if (REGION_LABELS[i].toUpperCase(Locale.ROOT).equals(normalized)) {
            return i;
         }
      }
      return switch (normalized) {
         case "EU-C", "EU-CENTRAL", "EUC" -> 0;
         case "EU-W", "EU-WEST", "EUW" -> 1;
         case "NA-E", "NA-EAST" -> 2;
         case "NA-W", "NA-WEST" -> 3;
         case "OCE", "OCEANIA" -> 5;
         default -> 2;
      };
   }

   public static String[] regionLabels() {
      return REGION_LABELS.clone();
   }

   public static String regionCommand(int regionTypeIndex) {
      int i = Math.clamp(regionTypeIndex, 0, REGION_COMMANDS.length - 1);
      return REGION_COMMANDS[i];
   }

   public static boolean bedrockBelow(LocalPlayer player, ClientLevel level) {
      if (player == null || level == null) {
         return false;
      }
      BlockPos below = player.blockPosition().below();
      return BaseFinderMining.isBedrock(level, below) || player.getY() <= level.getMinY() + 1;
   }
}
