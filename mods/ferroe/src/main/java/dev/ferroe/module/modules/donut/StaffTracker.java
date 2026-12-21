package dev.ferroe.module.modules.donut;

import dev.ferroe.module.modules.donut.StaffListModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class StaffTracker {
   private static final int SCAN_INTERVAL = 10;
   private final StaffListModule module;
   private volatile List current = List.of();
   private Set lastNames = new HashSet<>();
   private boolean primed;
   private int ticks;
   private static volatile List debugInject;

   public StaffTracker(StaffListModule module) {
      this.module = module;
   }

   public List current() {
      List<StaffEntry> inj = debugInject;
      return inj != null ? inj : this.current;
   }

   public void reset() {
      this.lastNames = new HashSet<>();
      this.primed = false;
      this.current = List.of();
      this.ticks = 0;
   }

   public void clear() {
      this.reset();
   }

   public void tick() {
      if (debugInject == null) {
         if (++this.ticks % 10 == 0) {
            this.scan();
         }
      }
   }

   private void scan() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      net.minecraft.client.multiplayer.ClientPacketListener conn = mc.getConnection();
      if (conn != null && mc.player != null) {
         StaffDetector.DetectConfig cfg = this.module.detectConfig();
         UUID self = mc.player.getUUID();
         Set<UUID> listed = new HashSet<>();

         for(net.minecraft.client.multiplayer.PlayerInfo pi : conn.getListedOnlinePlayers()) {
            listed.add(pi.getProfile().id());
         }

         List<StaffEntry> found = new ArrayList<>();

         for(net.minecraft.client.multiplayer.PlayerInfo info : conn.getOnlinePlayers()) {
            UUID id = info.getProfile().id();
            if (!id.equals(self)) {
               String name = info.getProfile().name();
               if (name != null && !name.isEmpty()) {
                  boolean vanished = info.getGameMode() == net.minecraft.world.level.GameType.SPECTATOR || !listed.contains(id);
                  if (!vanished || cfg.showVanished()) {
                     net.minecraft.world.scores.PlayerTeam team = info.getTeam();
                     StaffEntry entry = StaffDetector.classify(name, info.getTabListDisplayName(), team == null ? null : team.getPlayerPrefix(), team == null ? null : team.getPlayerSuffix(), team == null ? null : team.getName(), vanished, info.getLatency(), cfg);
                     if (entry != null) {
                        found.add(entry);
                     }
                  }
               }
            }
         }

         found.sort(Comparator.comparing(StaffEntry::vanished).thenComparing(Comparator.comparingInt(StaffEntry::priority).reversed()).thenComparing((ex) -> ex.name().toLowerCase(Locale.ROOT)));
         Set<String> names = new HashSet<>();

         for(StaffEntry e : found) {
            names.add(e.name());
         }

         // No announcement on arrival. The list itself is the readout — a staff
         // member appearing is visible the instant the row shows up, and a toast
         // plus a bell on top of that is noise you cannot act on any faster.

         this.lastNames = names;
         this.primed = true;
         this.current = List.copyOf(found);
      } else {
         this.current = List.of();
         this.lastNames = new HashSet<>();
         this.primed = false;
      }
   }

   public static void injectForTest(List entries) {
      debugInject = entries == null ? null : List.copyOf(entries);
   }

   public static void clearInject() {
      debugInject = null;
   }
}
