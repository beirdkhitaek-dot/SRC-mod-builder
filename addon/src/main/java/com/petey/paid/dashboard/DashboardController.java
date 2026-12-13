package com.petey.paid.dashboard;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.petey.addon.modules.TunnelFlyModule;
import com.petey.core.chat.ModuleChat;
import com.petey.core.chat.ModuleChat.Body;
import com.petey.core.event.ListenerHandle;
import com.petey.core.event.impl.PacketReceiveEvent;
import com.petey.core.module.ModuleRegistry;
import com.petey.core.module.setting.ActionSetting;
import com.petey.core.module.setting.BlockColorListSetting;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.ModeSetting;
import com.petey.core.module.setting.NumberSetting;
import com.petey.core.module.setting.Setting;
import com.petey.core.module.setting.StringListSetting;
import com.petey.core.module.setting.BlockColorListSetting.BlockEntry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DashboardController {
   private static final Logger LOGGER = LoggerFactory.getLogger("Petey+");
   private static final Pattern LEAVE_STACK_PATTERN = Pattern.compile("^\\d+x ");
   private static final Pattern PRICE_PATTERN = Pattern.compile("(?i)for\\s*\\$\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kmbt])?(?![a-z])");
   private static DashboardStats allTimeStats = new DashboardStats();
   private static DashboardStats currentRunStats = new DashboardStats();
   private static boolean runActive;
   private static boolean wasDead;
   private static boolean statsDirty;
   private static boolean hasPrevPosition;
   private static ListenerHandle packetReceiveListener;
   private static double prevX;
   private static double prevZ;
   private static final double[] recentXSamples = new double[11];
   private static final double[] recentZSamples = new double[11];
   private static int sampleCount;
   private static int sampleWriteIndex;
   private static int tickCounter;
   private static int autosaveTicks;
   private static String lastEventTag = "";
   private static String lastEventInfo = "";
   private static long lastEventEpochMs;
   private static TunnelFlyModule cachedModule;
   private static volatile String latestStateJson = "{\"inWorld\":false}";
   private static LocalHttpServer localHttpServer;

   private DashboardController() {
   }

   public static void init() {
      allTimeStats = DashboardStats.load();
      ClientTickEvents.END_CLIENT_TICK.register(DashboardController::onClientTick);
      ClientLifecycleEvents.CLIENT_STOPPING.register(DashboardController::onClientStopping);
   }

   public static void openInBrowser() {
      TunnelFlyModule var0 = getModule();

      try {
         String var1 = ensureLocalServerUrl();
         Util.getOperatingSystem().open(var1);
         if (var0 != null) {
            ModuleChat.sendAlways(var0, ModuleChat.body().text("Dashboard opened in your browser. Only this PC can reach it."));
         }
      } catch (Throwable var5) {
         LOGGER.warn("[TunnelFly Dashboard] could not start", var5);
         if (var0 != null) {
            Body var10001 = ModuleChat.body();
            String var4 = String.valueOf(var5);
            ModuleChat.sendAlways(var0, var10001.danger("The dashboard could not start: " + var4));
         }
      }
   }

   private static synchronized String ensureLocalServerUrl() {
      if (localHttpServer == null) {
         localHttpServer = LocalHttpServer.start(new DashboardCallback());
         LOGGER.info("[TunnelFly Dashboard] up on 127.0.0.1:{}", localHttpServer.getPort());
         latestStateJson = buildStateJson(MinecraftClient.getInstance(), getModule());
      }

      return localHttpServer.getBaseUrl();
   }

   private static synchronized void stopLocalServer() {
      if (localHttpServer != null) {
         localHttpServer.stop();
         localHttpServer = null;
      }
   }

   static String runOnClientThread(Supplier<String> var0) {
      try {
         return (String)MinecraftClient.getInstance().submit(var0).get(5L, TimeUnit.SECONDS);
      } catch (Exception e) {
         throw new RuntimeException(e);
      }
   }

   private static TunnelFlyModule getModule() {
      if (cachedModule == null) {
         cachedModule = (TunnelFlyModule)ModuleRegistry.get(TunnelFlyModule.class);
      }

      return cachedModule;
   }

   public static void recordEvent(String var0, String var1) {
      if (var0 != null) {
         switch (var0) {
            case "tick":
            case "look":
            case "click":
               return;
            case "acquire":
               withActiveRunStats(DashboardController::recordTunnel);
               break;
            case "leave":
               if (var1 != null && LEAVE_STACK_PATTERN.matcher(var1).find()) {
                  withActiveRunStats(DashboardController::recordBase);
               }
               break;
            case "rocket":
               withActiveRunStats(DashboardController::recordRocket);
               break;
            case "bought":
               withActiveRunStats(() -> recordBuy(var1));
         }

         lastEventTag = var0;
         lastEventInfo = var1 == null ? "" : var1;
         lastEventEpochMs = System.currentTimeMillis();
      }
   }

   private static void withActiveRunStats(Runnable var0) {
      TunnelFlyModule var1 = getModule();
      if (!runActive && var1 != null && var1.isEnabled()) {
         beginRun();
      }

      if (runActive) {
         var0.run();
         statsDirty = true;
      }
   }

   static double parsePrice(String var0) {
      if (var0 == null) {
         return 0.0;
      } else {
         Matcher var1 = PRICE_PATTERN.matcher(var0);
         if (!var1.find()) {
            return 0.0;
         } else {
            double var2;
            try {
               var2 = Double.parseDouble(var1.group(1).replace(",", ""));
            } catch (NumberFormatException var7) {
               return 0.0;
            }

            String var4 = var1.group(2) == null ? "" : var1.group(2).toLowerCase(Locale.ROOT);

            return var2 * switch (var4) {
               case "k" -> 1000.0;
               case "m" -> 1000000.0;
               case "b" -> 1.0E9;
               case "t" -> 1.0E12;
               default -> 1.0;
            };
         }
      }
   }

   private static void beginRun() {
      currentRunStats = new DashboardStats();
      runActive = true;
      wasDead = false;
      if (packetReceiveListener == null) {
         packetReceiveListener = PacketReceiveEvent.TYPE.listen(DashboardController.class, DashboardController::onPacketReceive);
      }
   }

   private static void endRun() {
      allTimeStats.add(currentRunStats);
      runActive = false;
      if (packetReceiveListener != null) {
         packetReceiveListener.remove();
         packetReceiveListener = null;
      }

      allTimeStats.save();
      statsDirty = false;
      autosaveTicks = 0;
   }

   private static DashboardStats computeTotalStats() {
      if (!runActive) {
         return allTimeStats;
      } else {
         DashboardStats var0 = new DashboardStats();
         var0.add(allTimeStats);
         var0.add(currentRunStats);
         return var0;
      }
   }

   private static void saveStats() {
      computeTotalStats().save();
      statsDirty = false;
      autosaveTicks = 0;
   }

   private static void onPacketReceive(PacketReceiveEvent var0) {
      if (runActive) {
         inspectPacketForTotemPop(var0.packet);
      }
   }

   private static void inspectPacketForTotemPop(Packet var0) {
      MinecraftClient var1 = MinecraftClient.getInstance();
      if (var0 instanceof BundlePacket<?> var2) {
         for (Packet<?> var5 : var2.getPackets()) {
            inspectPacketForTotemPop(var5);
         }
      } else if (var0 instanceof EntityStatusS2CPacket var3
         && var3.getStatus() == 35
         && var1.world != null
         && var1.player != null
         && var3.getEntity(var1.world) == var1.player) {
         currentRunStats.totemsPopped++;
         statsDirty = true;
      }
   }

   private static void onClientTick(MinecraftClient var0) {
      TunnelFlyModule var1 = getModule();
      int var2 = var1 != null && var1.isEnabled() ? 1 : 0;
      if (var2 != 0 && !runActive) {
         beginRun();
      } else if (var2 == 0 && runActive) {
         endRun();
      }

      ClientPlayerEntity var3 = var0.player;
      if (var3 != null && var0.world != null) {
         double var4 = var3.getX();
         double var6 = var3.getZ();
         double var8 = hasPrevPosition ? Math.hypot(var4 - prevX, var6 - prevZ) : 0.0;
         int var10 = var8 > 10.0 ? 1 : 0;
         if (var10 != 0) {
            sampleCount = 0;
         }

         recentXSamples[sampleWriteIndex] = var4;
         recentZSamples[sampleWriteIndex] = var6;
         sampleWriteIndex = (sampleWriteIndex + 1) % recentXSamples.length;
         sampleCount = Math.min(sampleCount + 1, recentXSamples.length);
         boolean var11 = var3.isDead();
         if (runActive && !var0.isPaused()) {
            String var12 = TunnelFlyModule.getStateName();
            if ("FLY".equals(var12)) {
               currentRunStats.flyTicks++;
               if (hasPrevPosition && var10 == 0) {
                  currentRunStats.blocksFlown += var8;
               }

               statsDirty = true;
            } else if ("DESCEND".equals(var12) || "TUNNEL".equals(var12) || "ACQUIRE".equals(var12)) {
               currentRunStats.digTicks++;
               statsDirty = true;
            }

            if (var11 && !wasDead) {
               currentRunStats.deaths++;
               statsDirty = true;
            }
         }

         wasDead = var11;
         prevX = var4;
         prevZ = var6;
         hasPrevPosition = true;
      } else {
         hasPrevPosition = false;
         sampleCount = 0;
      }

      tickCounter++;
      if ((localHttpServer != null || var1 != null && var1.isDashboardOnSiteEnabled()) && tickCounter % 5 == 0) {
         latestStateJson = buildStateJson(var0, var1);
      }

      if (statsDirty && ++autosaveTicks >= 1200) {
         saveStats();
      }

      if (tickCounter % 20 == 0) {
         checkDashboardTestHook(var0);
      }
   }

   static String buildStateJson(MinecraftClient var0, TunnelFlyModule var1) {
      JsonObject var2 = new JsonObject();
      var2.addProperty("ts", System.currentTimeMillis());
      var2.addProperty("version", FabricLoader.getInstance().getModContainer("petey-paid").map(DashboardController::getModVersion).orElse("?"));
      var2.addProperty("build", "pb1:b678ad360292cbe732d3f622f513f556");
      int var3 = var1 != null && var1.isEnabled() ? 1 : 0;
      String var4 = TunnelFlyModule.getStateName();
      var2.addProperty("on", Boolean.valueOf(var3 != 0));
      var2.addProperty("state", var4 == null ? (var3 != 0 ? "STARTING" : "OFF") : var4);
      var2.addProperty("doing", describeActivity(var4, var3 != 0));
      ClientPlayerEntity var5 = var0.player;
      int var6 = var5 != null && var0.world != null ? 1 : 0;
      var2.addProperty("inWorld", Boolean.valueOf(var6 != 0));
      if (var6 != 0) {
         var2.addProperty("x", (int)Math.floor(var5.getX()));
         var2.addProperty("y", (int)Math.floor(var5.getY()));
         var2.addProperty("z", (int)Math.floor(var5.getZ()));
         var2.addProperty("speed", Math.round(computeSpeedBps() * 10.0) / 10.0);
         var2.addProperty("health", Math.round(var5.getHealth() * 10.0) / 10.0);
         var2.addProperty("maxHealth", Math.round(var5.getMaxHealth() * 10.0) / 10.0);
         var2.addProperty("food", var5.getHungerManager().getFoodLevel());
         var2.addProperty("totems", countItem(var5.getInventory(), Items.TOTEM_OF_UNDYING));
         var2.addProperty("rockets", countItem(var5.getInventory(), Items.FIREWORK_ROCKET));
      }

      if (var1 != null && findSetting(var1, "propulsion") instanceof ModeSetting var7) {
         var2.addProperty("propulsion", var7.get());
      }

      JsonObject var13 = new JsonObject();
      var13.addProperty("tag", lastEventTag);
      String var10002;
      if (lastEventInfo.length() > 200) {
         String var12 = lastEventInfo.substring(0, 200);
         var10002 = var12 + "...";
      } else {
         var10002 = lastEventInfo;
      }

      var13.addProperty("info", var10002);
      var13.addProperty("secondsAgo", lastEventEpochMs == 0L ? -1L : (System.currentTimeMillis() - lastEventEpochMs) / 1000L);
      var2.add("last", var13);
      var2.addProperty("runActive", runActive);
      var2.add("run", currentRunStats.toSummaryJson());
      var2.add("allTime", computeTotalStats().toSummaryJson());
      long var14 = 0L;
      if (var1 != null) {
         for (Setting var11 : var1.settings()) {
            var14 += var11.revision();
         }
      }

      var2.addProperty("settingsRev", var14);
      return var2.toString();
   }

   private static String describeActivity(String var0, boolean var1) {
      if (!var1) {
         return "Off";
      } else if (var0 == null) {
         return "Starting";
      } else {
         return switch (var0) {
            case "DESCEND" -> "Digging down";
            case "TUNNEL" -> "Tunnelling";
            case "ACQUIRE" -> "Cutting into a tunnel";
            case "FLY" -> "Flying";
            case "LEAVING" -> "Leaving";
            default -> var0;
         };
      }
   }

   private static double computeSpeedBps() {
      if (sampleCount < 2) {
         return 0.0;
      } else {
         int var0 = sampleCount - 1;
         int var1 = (sampleWriteIndex - 1 + recentXSamples.length) % recentXSamples.length;
         int var2 = (sampleWriteIndex - 1 - var0 + recentXSamples.length * 2) % recentXSamples.length;
         return Math.hypot(recentXSamples[var1] - recentXSamples[var2], recentZSamples[var1] - recentZSamples[var2]) * 20.0 / var0;
      }
   }

   private static int countItem(PlayerInventory var0, Item var1) {
      int var2 = 0;

      for (int var3 = 0; var3 < var0.size(); var3++) {
         ItemStack var4 = var0.getStack(var3);
         if (var4.isOf(var1)) {
            var2 += var4.getCount();
         }
      }

      return var2;
   }

   private static Setting findSetting(TunnelFlyModule var0, String var1) {
      for (Setting var3 : var0.settings()) {
         if (var3.id().equals(var1)) {
            return var3;
         }
      }

      return null;
   }

   static String buildSettingsJson() {
      TunnelFlyModule var0 = getModule();
      JsonObject var1 = new JsonObject();
      JsonArray var2 = new JsonArray();
      long var3 = 0L;
      if (var0 != null) {
         for (Setting var6 : var0.settings()) {
            var3 += var6.revision();
            if (!(var6 instanceof ActionSetting) && !var6.isSecret()) {
               var2.add(serializeSetting(var6));
            }
         }
      }

      var1.addProperty("rev", var3);
      var1.add("settings", var2);
      return var1.toString();
   }

   private static JsonObject serializeSetting(Setting var0) {
      JsonObject var1 = new JsonObject();
      var1.addProperty("id", var0.id());
      var1.addProperty("name", var0.name());
      var1.addProperty("visible", var0.isVisible());
      if (var0 instanceof BooleanSetting var2) {
         var1.addProperty("kind", "bool");
         var1.addProperty("value", var2.get());
      } else if (var0 instanceof NumberSetting var3) {
         var1.addProperty("kind", "number");
         var1.addProperty("value", var3.get());
         var1.addProperty("min", var3.min());
         var1.addProperty("max", var3.max());
         var1.addProperty("step", var3.step());
      } else if (var0 instanceof ModeSetting var4) {
         var1.addProperty("kind", "mode");
         var1.addProperty("value", var4.get());
         JsonArray var7 = new JsonArray();
         var4.modes().forEach(var7::add);
         var1.add("modes", var7);
      } else if (var0 instanceof StringListSetting var5) {
         var1.addProperty("kind", "list");
         JsonArray var12 = new JsonArray();
         var5.get().forEach(var12::add);
         var1.add("value", var12);
         var1.addProperty("max", 64);
      } else if (var0 instanceof BlockColorListSetting var6) {
         var1.addProperty("kind", "blocks");
         JsonArray var13 = new JsonArray();

         for (BlockEntry var9 : var6.selected()) {
            String var14;
            if (var6.hasAmounts()) {
               var14 = var9.id();
               int var10 = var6.amount(var9);
               String var11 = var14;
               var14 = var11 + "=" + var10;
            } else {
               var14 = var9.id();
            }

            var13.add(var14);
         }

         var1.add("value", var13);
         var1.addProperty("amounts", var6.hasAmounts());
      } else {
         var1.addProperty("kind", "other");
         var1.add("value", var0.serialize());
      }

      return var1;
   }

   static String executeControlAction(String var0) {
      TunnelFlyModule var1 = getModule();
      MinecraftClient var2 = MinecraftClient.getInstance();
      if (var1 == null) {
         return statusJson(false, "TunnelFly isn't loaded.");
      } else {
         String var3 = var0 == null ? "" : var0;
         switch (var3) {
            case "start":
               if (var2.player != null && var2.world != null) {
                  if (!var1.isEnabled()) {
                     var1.setEnabled(true);
                  }

                  return statusJson(var1.isEnabled(), var1.isEnabled() ? "Started." : "TunnelFly did not start.");
               }

               return statusJson(false, "Join a world first.");
            case "stop":
               if (var1.isEnabled()) {
                  var1.setEnabled(false);
               }

               return statusJson(!var1.isEnabled(), "Stopped.");
            case "rtp":
               boolean var5 = TunnelFlyModule.requestLeaveFromDashboard();
               return statusJson(var5, var5 ? "/rtp asked: it lands first if it's flying, then starts over there." : "TunnelFly isn't running.");
            default:
               return statusJson(false, "Unknown action.");
         }
      }
   }

   static String applySettingValue(String var0, JsonElement var1) {
      TunnelFlyModule var2 = getModule();
      if (var2 == null) {
         return statusJson(false, "TunnelFly isn't loaded.");
      } else {
         Setting var3 = var0 == null ? null : findSetting(var2, var0);
         if (var3 != null && !(var3 instanceof ActionSetting) && !var3.isSecret()) {
            try {
               if (var3 instanceof BooleanSetting var5) {
                  var5.set(var1.getAsBoolean());
               } else if (var3 instanceof NumberSetting var6) {
                  float var9 = var1.getAsFloat();
                  if (!Float.isFinite(var9)) {
                     return statusJson(false, "Not a number.");
                  }

                  var6.set(var9);
               } else if (var3 instanceof ModeSetting var7) {
                  String var22 = var1.getAsString();
                  if (!var7.modes().contains(var22)) {
                     return statusJson(false, "Not one of its choices.");
                  }

                  var7.set(var22);
               } else if (var3 instanceof StringListSetting var8) {
                  JsonArray var23 = new JsonArray();

                  for (JsonElement var11 : var1.getAsJsonArray()) {
                     String var12 = var11.getAsString().trim();
                     if (!var12.isEmpty() && var23.size() < 64) {
                        var23.add(var12);
                     }
                  }

                  var8.deserialize(var23);
               } else {
                  if (!(var3 instanceof BlockColorListSetting var4)) {
                     return statusJson(false, "Change this one in the game.");
                  }

                  LinkedHashSet<String> var24 = new LinkedHashSet<>();
                  HashMap<String, Integer> var25 = new HashMap<>();
                  ArrayList<String> var26 = new ArrayList<>();

                  for (JsonElement var13 : var1.getAsJsonArray()) {
                     String var14 = var13.getAsString().trim();
                     if (!var14.isEmpty()) {
                        int var15 = var14.indexOf(61);
                        String var16 = var15 < 0 ? "" : var14.substring(var15 + 1).trim();
                        if (var15 >= 0) {
                           var14 = var14.substring(0, var15).trim();
                        }

                        if (!var14.contains(":")) {
                           var14 = "minecraft:" + var14;
                        }

                        if (var4.entry(var14) == null) {
                           var26.add(var14);
                        } else {
                           var24.add(var14);
                           if (!var16.isEmpty()) {
                              if (!var16.matches("\\d{1,4}") || Integer.parseInt(var16) < 1) {
                                 return statusJson(false, "The amount of " + var14 + " is not a number from 1 to 9999.");
                              }

                              var25.put(var14, Integer.parseInt(var16));
                           }
                        }
                     }
                  }

                  if (!var26.isEmpty()) {
                     String var19 = String.join(", ", var26);
                     return statusJson(false, "Unknown blocks: " + var19);
                  }

                  for (BlockEntry var31 : var4.selected()) {
                     if (!var24.contains(var31.id())) {
                        var4.deselect(var31);
                     }
                  }

                  for (String var32 : var24) {
                     var4.select(var4.entry(var32));
                  }

                  if (var4.hasAmounts()) {
                     for (Entry var33 : var25.entrySet()) {
                        var4.setAmount(var4.entry((String)var33.getKey()), (Integer)var33.getValue());
                     }
                  }
               }
            } catch (RuntimeException var20) {
               return statusJson(false, "Not a value for this setting.");
            }

            JsonObject var21 = new JsonObject();
            var21.addProperty("ok", true);
            var21.add("setting", serializeSetting(var3));
            return var21.toString();
         } else {
            return statusJson(false, "No such setting.");
         }
      }
   }

   private static String statusJson(boolean var0, String var1) {
      JsonObject var2 = new JsonObject();
      var2.addProperty("ok", var0);
      var2.addProperty("message", var1);
      return var2.toString();
   }

   private static void checkDashboardTestHook(MinecraftClient var0) {
      Path var1 = var0.runDirectory.toPath().resolve("petey-dashboard.test");
      if (Files.exists(var1)) {
         try {
            Files.delete(var1);
            String var2 = ensureLocalServerUrl();
            Files.writeString(var0.runDirectory.toPath().resolve("petey-dashboard-url.txt"), var2, StandardCharsets.UTF_8);
            LOGGER.info("[TunnelFly Dashboard] test: address written to petey-dashboard-url.txt");
         } catch (LinkageError | Exception var3) {
            LOGGER.warn("[TunnelFly Dashboard] test hook: {}", var3.toString());
         }
      }
   }

   private static String getModVersion(ModContainer var0) {
      return var0.getMetadata().getVersion().getFriendlyString();
   }

   private static void recordBuy(String var0) {
      currentRunStats.buys++;
      currentRunStats.moneySpent = currentRunStats.moneySpent + parsePrice(var0);
   }

   private static void recordRocket() {
      currentRunStats.rockets++;
   }

   private static void recordBase() {
      currentRunStats.bases++;
   }

   private static void recordTunnel() {
      currentRunStats.tunnels++;
   }

   private static String lambdaApplySetting(String var0, JsonElement var1) {
      return applySettingValue(var0, var1);
   }

   private static String lambdaExecuteControl(String var0) {
      return executeControlAction(var0);
   }

   private static void onClientStopping(MinecraftClient var0) {
      saveStats();
      stopLocalServer();
   }
}
