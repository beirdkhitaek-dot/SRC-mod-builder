package com.petey.addon.modules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.petey.addon.PeteyAddon;
import com.petey.addon.hud.DragBox;
import com.petey.addon.hud.HudAlpha;
import com.petey.addon.hud.ImCanvas;
import com.petey.addon.map.DonutRegions;
import com.petey.addon.map.StaffChange;
import com.petey.addon.map.StaffEntry;
import com.petey.addon.map.StaffPanelModel;
import com.petey.addon.map.StaffPanelRenderer;
import com.petey.addon.map.DonutRegions.Spot;
import com.petey.addon.staff.DonutRanks;
import com.petey.addon.staff.StaffToastHud;
import com.petey.core.chat.ModuleChat;
import com.petey.core.event.EventHandler;
import com.petey.core.event.impl.TickEvent;
import com.petey.core.module.ClientModule;
import com.petey.core.module.HudOverlayProvider;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.NumberSetting;
import imgui.ImDrawList;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Local client-side replacement for StaffAlertsModule.
 *
 * NOTE: This is NOT the original Petey+ server-side implementation. The original
 * mod polled Petey's `/v1/staff` endpoint, which relied on server-side tracking
 * bots to monitor staff across all DonutSMP regions. Because that cloud feed was
 * removed, this version recreates staff detection locally by matching the
 * client's current shard tab list against the public DonutSMP Wiki staff roster
 * (donutsmpwiki.com) and attributing sightings to the player's current region.
 */
public final class StaffAlertsModule extends ClientModule implements HudOverlayProvider {
   private static final Logger LOGGER = LoggerFactory.getLogger("Petey+");
   private static final Pattern MC_USERNAME_PATTERN = Pattern.compile("^[.]?[A-Za-z0-9_]{1,16}$");
   private static final Identifier STAFF_ALERT_SOUND_ID = Identifier.of("petey-addon", "staff_live");
   private static final Set<String> KNOWN_DONUT_STAFF = Set.of(
      // Owner & Management (source: donutsmpwiki.com)
      "drdonutt", "archivepedro", "evify", "noahvdaa", "zababi", "0g9", "owen1212055",
      // Sr Admin & Admin
      "w1zox_", "itszdeath", "fluffymaster07", "gsmusie", "frwost",
      // Sr Mod & Mod
      "pastagamer", "bloodspulse", "showered", "munkerlich", "_chaon", "0gsummer",
      // Sr Helper & Helper
      "fallerfly", "bobisfound", "napooo_", "u_vv", "auzzitech", "zeef69", "frenk_btw",
      "ryuui_", "lzouzmp5", "dough4", "captainmoose35", "cryptodaveyt", "8d50",
      "auwill", "shyaly", "2dey", "m1xel79", "applynow"
   );
   private volatile List<StaffSighting> onlineStaff = List.of();
   private volatile boolean hasData;
   private volatile boolean botOffline;
   private volatile StaffChange latestChange;
   private volatile long lastFetchTimeMs;
   private final Set<String> warnedStaffInRegion = new HashSet<>();
   private boolean initialRegionSeeded;
   private int lastRegionId = -2;
   private ScheduledExecutorService pollExecutor;
   private int tickCounter;
   private final ConcurrentHashMap<String, Long> recentChangesFadeUntilMs = new ConcurrentHashMap<>();
   private final NumberSetting textSizeSetting = (NumberSetting)this.addSetting("text-size", new NumberSetting("Text Size", 16.0F, 12.0F, 28.0F).step(1.0F));
   private final NumberSetting opacitySetting = (NumberSetting)this.addSetting("opacity", HudAlpha.setting());
   private final BooleanSetting warnInRegionSetting = (BooleanSetting)this.addSetting("warn-region", new BooleanSetting("Warn: Staff In My Region", true));
   private final BooleanSetting warnOnScreenSetting = (BooleanSetting)this.addSetting("warn-on-screen", new BooleanSetting("Warn On Screen", true));
   private final BooleanSetting warningSoundSetting = (BooleanSetting)this.addSetting("sound", new BooleanSetting("Warning Sound", true));
   private final NumberSetting staleMinutesSetting = (NumberSetting)this.addSetting("stale", new NumberSetting("Fade After (minutes)", 5.0F, 1.0F, 30.0F).step(1.0F));
   private final DragBox dragBox = new DragBox(
         (NumberSetting)this.addSetting("pos-x", DragBox.coord("X")), (NumberSetting)this.addSetting("pos-y", DragBox.coord("Y"))
      )
      .resizes(this.textSizeSetting);

   public StaffAlertsModule() {
      super(
         "peteys-staff-map",
         "Petey's StaffMap Alerts",
         "Which region every online staff member is in, live: a list by region with their heads, each name in its region's colour, and the latest staff change (joined, left, moved). A staff member who has just changed pulses in the panel. Warns you when one moves into your region. Made by Petey.",
         PeteyAddon.CATEGORY
      );
      this.usesNotifications();
   }

   protected void onEnable() {
      this.recentChangesFadeUntilMs.clear();
      this.onlineStaff = List.of();
      this.hasData = false;
      this.botOffline = false;
      this.latestChange = null;
      this.warnedStaffInRegion.clear();
      this.initialRegionSeeded = false;
      this.lastRegionId = -2;
   }

   protected void onDisable() {
      if (this.pollExecutor != null) {
         this.pollExecutor.shutdownNow();
         this.pollExecutor = null;
      }

      StaffToastHud.clear();
   }

   private void scanLocalTabList(MinecraftClient client, Spot currentSpot) {
      ClientPlayNetworkHandler net = client.getNetworkHandler();
      if (net == null) {
         this.hasData = false;
         return;
      }

      long now = System.currentTimeMillis();
      this.recentChangesFadeUntilMs.values().removeIf(t -> isFadeExpired(now, t));

      int regionId = currentSpot != null ? currentSpot.region() : -1;
      String regionName = (regionId >= 0 && regionId < DonutRegions.NAMES.length)
         ? DonutRegions.NAMES[regionId]
         : "Unknown";

      Map<String, StaffSighting> prevByLower = new HashMap<>();
      for (StaffSighting s : this.onlineStaff) {
         prevByLower.put(s.name().toLowerCase(Locale.ROOT), s);
      }

      List<StaffSighting> found = new ArrayList<>();
      Set<String> foundLower = new HashSet<>();
      for (PlayerListEntry entry : net.getPlayerList()) {
         if (entry.getProfile() == null || entry.getProfile().name() == null) {
            continue;
         }
         String name = entry.getProfile().name();
         String lower = name.toLowerCase(Locale.ROOT);
         if (KNOWN_DONUT_STAFF.contains(lower) && MC_USERNAME_PATTERN.matcher(name).matches() && foundLower.add(lower)) {
            found.add(new StaffSighting(name, regionId, regionName, 0));
            if (this.hasData && !prevByLower.containsKey(lower)) {
               this.latestChange = new StaffChange("join", name, null, regionName, 0);
               this.recentChangesFadeUntilMs.put(lower, now + 12000L);
            }
         }
      }

      if (this.hasData) {
         for (Map.Entry<String, StaffSighting> prev : prevByLower.entrySet()) {
            if (!foundLower.contains(prev.getKey())) {
               StaffSighting s = prev.getValue();
               this.latestChange = new StaffChange("leave", s.name(), s.regionName(), null, 0);
               this.recentChangesFadeUntilMs.put(prev.getKey(), now + 12000L);
               break;
            }
         }
      }

      found.sort(StaffAlertsModule::compareSightingsByName);
      this.onlineStaff = found;
      this.botOffline = false;
      this.hasData = true;
      this.lastFetchTimeMs = now;
   }

   private static int resolveRegionIndex(String var0) {
      String var1 = var0 == null ? "" : var0.trim().replace('_', ' ').replace('-', ' ');

      for (int var2 = 0; var2 < ((String[])DonutRegions.NAMES).length; var2++) {
         if (DonutRegions.NAMES[var2].equalsIgnoreCase(var1)) {
            return var2;
         }
      }

      return -1;
   }

   private static StaffChange parseLatestChange(JsonObject var0) {
      try {
         JsonArray var1 = var0.has("changes") && var0.get("changes").isJsonArray() ? var0.getAsJsonArray("changes") : null;
         if (var1 != null && !var1.isEmpty()) {
            JsonObject var2 = var1.get(0).getAsJsonObject();
            String var3 = getTrimmedJsonString(var2, "kind");
            String var4 = getTrimmedJsonString(var2, "name");
            String var5 = getTrimmedJsonString(var2, "from");
            String var6 = getTrimmedJsonString(var2, "to");
            if (var3 != null && var4 != null && MC_USERNAME_PATTERN.matcher(var4).matches()) {
               int var7 = switch (var3) {
                  case "join" -> var6 != null ? 1 : 0;
                  case "leave" -> var5 != null ? 1 : 0;
                  case "move" -> var5 != null && var6 != null ? 1 : 0;
                  default -> 0;
               };
               int var8 = var2.has("ageSec") && !var2.get("ageSec").isJsonNull() ? var2.get("ageSec").getAsInt() : 0;
               return var7 != 0 ? new StaffChange(var3, var4, var5, var6, Math.max(0, var8)) : null;
            } else {
               return null;
            }
         } else {
            return null;
         }
      } catch (RuntimeException var10) {
         return null;
      }
   }

   private void updateRecentChangeFades(JsonObject var1, long var2) {
      this.recentChangesFadeUntilMs.values().removeIf(t -> isFadeExpired(var2, t));

      try {
         JsonArray var4 = var1.has("changes") && var1.get("changes").isJsonArray() ? var1.getAsJsonArray("changes") : null;
         if (var4 == null) {
            return;
         }

         for (JsonElement var6 : var4) {
            JsonObject var7 = var6.getAsJsonObject();
            String var8 = getTrimmedJsonString(var7, "name");
            int var9 = var7.has("ageSec") && !var7.get("ageSec").isJsonNull() ? var7.get("ageSec").getAsInt() : 9999;
            if (var8 != null && MC_USERNAME_PATTERN.matcher(var8).matches() && var9 >= 0 && var9 < 12) {
               this.recentChangesFadeUntilMs.merge(var8.toLowerCase(Locale.ROOT), var2 + (12 - var9) * 1000L, Math::max);
            }
         }
      } catch (RuntimeException var10) {
      }
   }

   private static String getTrimmedJsonString(JsonObject var0, String var1) {
      if (var0.has(var1) && !var0.get(var1).isJsonNull()) {
         String var2 = var0.get(var1).getAsString().trim();
         return !var2.isEmpty() && var2.length() <= 24 ? var2 : null;
      } else {
         return null;
      }
   }

   @EventHandler
   public void onTick(TickEvent var1) {
      MinecraftClient var2 = MinecraftClient.getInstance();
      ClientPlayerEntity var3 = var2.player;
      if (var3 != null && var2.world != null && ++this.tickCounter % 20 == 0) {
         Spot var4 = DonutRegions.at(getOverworldScaledX(var2, var3), getOverworldScaledZ(var2, var3));
         this.scanLocalTabList(var2, var4);
         int var5 = var4 == null ? -1 : var4.region();
         if (var5 != this.lastRegionId) {
            this.lastRegionId = var5;
            this.warnedStaffInRegion.clear();
            this.initialRegionSeeded = false;
         }

         HashSet var6 = new HashSet();
         int var7 = (int)(this.staleMinutesSetting.get() * 60.0F);

         for (StaffSighting var9 : this.onlineStaff) {
            if (var4 != null && var9.ageSec() <= var7 && var9.region() == var4.region()) {
               String var10 = var9.name().toLowerCase(Locale.ROOT);
               var6.add(var10);
               if (this.warnedStaffInRegion.add(var10) && this.initialRegionSeeded && this.warnInRegionSetting.get()) {
                  this.sendRegionWarning(var9);
               }
            }
         }

         this.warnedStaffInRegion.retainAll(var6);
         this.initialRegionSeeded = true;
      }
   }

   private void sendRegionWarning(StaffSighting var1) {
      String var2 = DonutRegions.NAMES[var1.region()];
      ModuleChat.send(
         this,
         ModuleChat.body()
            .append(Text.empty().append(DonutRanks.styled(var1.name())).append(Text.literal(" is in YOUR region (" + var2 + ")").withColor(16731486)))
      );
      if (this.warnOnScreenSetting.get()) {
         StaffToastHud.pushEvent(var1.name(), var2, DonutRegions.COLORS[var1.region()]);
      }

      if (this.warningSoundSetting.get()) {
         MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(STAFF_ALERT_SOUND_ID), 1.0F, 0.9F));
      }
   }

   private static double getOverworldScaledX(MinecraftClient var0, ClientPlayerEntity var1) {
      return var1.getX() * (var0.world.getRegistryKey() == World.NETHER ? 8.0 : 1.0);
   }

   private static double getOverworldScaledZ(MinecraftClient var0, ClientPlayerEntity var1) {
      return var1.getZ() * (var0.world.getRegistryKey() == World.NETHER ? 8.0 : 1.0);
   }

   public boolean isHudOverlayEnabled() {
      MinecraftClient var1 = MinecraftClient.getInstance();
      return (this.isEnabled() && var1.player != null && var1.world != null && !var1.options.hudHidden);
   }

   public void renderHudOverlay(ImDrawList var1, float var2, float var3) {
      HudAlpha.set(this.opacitySetting.get());

      try {
         this.drawPanel(var1, var2, var3);
      } finally {
         HudAlpha.reset();
      }
   }

   private void drawPanel(ImDrawList var1, float var2, float var3) {
      MinecraftClient var4 = MinecraftClient.getInstance();
      ClientPlayerEntity var5 = var4.player;
      List<StaffSighting> var6 = this.onlineStaff;
      int var7 = (int)(this.staleMinutesSetting.get() * 60.0F);
      ArrayList<StaffEntry> var8 = new ArrayList<>(var6.size());

      for (StaffSighting var10 : var6) {
         var8.add(new StaffEntry(var10.name(), var10.region(), var10.regionName(), var10.ageSec() > var7 || this.botOffline));
      }

      String var10000;
      if (!this.hasData) {
         var10000 = "no data";
      } else if (this.botOffline) {
         var10000 = "bot offline";
      } else if (var6.isEmpty()) {
         var10000 = "no staff";
      } else {
         int var20 = var6.size();
         var10000 = var20 + " staff";
      }

      String var21 = var10000;
      StaffChange var22 = this.latestChange;
      if (var22 != null) {
         int var11 = var22.ageSec() + (int)Math.max(0L, (System.currentTimeMillis() - this.lastFetchTimeMs) / 1000L);
         var22 = new StaffChange(var22.kind(), var22.name(), var22.from(), var22.to(), var11);
      }

      Spot var23 = DonutRegions.at(getOverworldScaledX(var4, var5), getOverworldScaledZ(var4, var5));
      long var12 = System.currentTimeMillis();
      HashSet<String> var14 = new HashSet<>();
      this.recentChangesFadeUntilMs.forEach((k, v) -> collectActiveFadeNames(var12, var14, k, v));
      float var15 = 0.5F + 0.5F * (float)Math.sin(var12 % 800L / 800.0 * Math.PI * 2.0);
      StaffPanelModel var16 = new StaffPanelModel(
         var8, var23 == null ? -1 : var23.region(), var21, !this.hasData || this.botOffline, var22, Math.round(this.textSizeSetting.get()), var14, var15
      );
      ImCanvas var17 = new ImCanvas(var1);
      float[] var18 = StaffPanelRenderer.measureSize(var17, var16);
      float[] var19 = this.dragBox.place(var1, var18[0], var18[1], var2, var3, 10.0F, 10.0F);
      StaffPanelRenderer.render(var17, var16, var19[0], var19[1]);
   }

   private static void collectActiveFadeNames(long var0, Set var2, String var3, Long var4) {
      if (var4 > var0) {
         var2.add(var3);
      }
   }

   private static boolean isFadeExpired(long var0, Long var2) {
      return (var2 <= var0);
   }

   private static int compareSightingsByName(StaffSighting var0, StaffSighting var1) {
      return var0.name().compareToIgnoreCase(var1.name());
   }

   private static Thread newDaemonThread(Runnable var0) {
      Thread var1 = new Thread(var0, "Petey Staff Alerts");
      var1.setDaemon(true);
      return var1;
   }
}
