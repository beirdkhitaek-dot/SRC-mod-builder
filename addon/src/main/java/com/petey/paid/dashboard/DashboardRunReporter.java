package com.petey.paid.dashboard;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;

final class DashboardRunReporter {
   private static final Set PRIORITY_EVENT_KINDS = Set.of("base", "player", "tunnel", "stop");
   private static long cachedRunsFileSize = -1L;
   private static long cachedRunsFileMtime = -1L;
   private static JsonObject cachedSummaryPayload;
   private static final String[] SUMMARY_COPY_KEYS = new String[]{
      "start",
      "end",
      "durationSec",
      "flown",
      "dug",
      "tunnels",
      "flights",
      "chunks",
      "chunksPerHour",
      "setbacks",
      "corrections",
      "healthLost",
      "flyAvg",
      "flyTop"
   };

   private DashboardRunReporter() {
   }

   private static Path runsFilePath() {
      return MinecraftClient.getInstance().runDirectory.toPath().resolve("petey-tunnelfly-maps").resolve("runs.jsonl");
   }

   private static void streamRuns(RunRecordConsumer var0) {
      Path var1 = runsFilePath();
      if (Files.exists(var1)) {
         String var3;
         try (BufferedReader var2 = Files.newBufferedReader(var1, StandardCharsets.UTF_8)) {
            while ((var3 = var2.readLine()) != null) {
               int var4 = var3.length();
               if (var4 >= 2 && var3.charAt(0) == '{' && var3.charAt(var4 - 1) == '}') {
                  try {
                     JsonElement var5 = JsonParser.parseString(var3);
                     if (var5.isJsonObject() && var5.getAsJsonObject().has("end")) {
                        var0.accept(var5.getAsJsonObject());
                     }
                  } catch (RuntimeException var7) {
                  }
               }
            }
         } catch (IOException e) {
            throw new RuntimeException(e);
         }
      }
   }

   private static JsonObject summarizeRun(JsonObject var0) {
      JsonObject var1 = new JsonObject();
      var1.addProperty("id", String.valueOf(var0.get("end").getAsLong()));

      for (String var5 : SUMMARY_COPY_KEYS) {
         if (var0.has(var5) && var0.get(var5).isJsonPrimitive()) {
            var1.add(var5, var0.get(var5));
         }
      }

      for (String var13 : new String[]{"server", "why"}) {
         if (var0.has(var13) && var0.get(var13).isJsonPrimitive()) {
            var1.add(var13, var0.get(var13));
         }
      }

      if (var0.has("stateSec") && var0.get("stateSec").isJsonArray()) {
         var1.add("stateSec", var0.get("stateSec"));
      }

      int var8 = 0;
      int var10 = 0;
      if (var0.has("events") && var0.get("events").isJsonArray()) {
         for (JsonElement var14 : var0.getAsJsonArray("events")) {
            if (var14.isJsonObject() && var14.getAsJsonObject().has("k")) {
               String var6 = var14.getAsJsonObject().get("k").getAsString();
               if (var6.equals("base")) {
                  var8++;
               } else if (var6.equals("player")) {
                  var10++;
               }
            }
         }
      }

      var1.addProperty("bases", var8);
      var1.addProperty("players", var10);
      return var1;
   }

   private static synchronized JsonObject loadRecentRunSummaries() {
      Path var0 = runsFilePath();
      long var1;
      long var3;
      try {
         var1 = Files.exists(var0) ? Files.size(var0) : 0L;
         var3 = Files.exists(var0) ? Files.getLastModifiedTime(var0).toMillis() : 0L;
      } catch (IOException e) {
         throw new RuntimeException(e);
      }
      if (cachedSummaryPayload != null && var1 == cachedRunsFileSize && var3 == cachedRunsFileMtime) {
         return cachedSummaryPayload;
      } else {
         ArrayDeque<JsonObject> var5 = new ArrayDeque<>();
         int[] var6 = new int[]{0};
         streamRuns(obj -> lambdaCollectRunSummary(var6, var5, obj));
         JsonArray var7 = new JsonArray();

         for (JsonObject var9 : var5) {
            var7.add(var9);
         }

         JsonObject var10 = new JsonObject();
         var10.add("runs", var7);
         var10.addProperty("more", var6[0] > 200);
         cachedSummaryPayload = var10;
         cachedRunsFileSize = var1;
         cachedRunsFileMtime = var3;
         return var10;
      }
   }

   private static JsonObject loadRunById(String var0) {
      long var1;
      try {
         var1 = Long.parseLong(var0);
      } catch (NumberFormatException var6) {
         return null;
      }

      JsonObject[] var3 = new JsonObject[]{null};
      streamRuns(obj -> lambdaMatchRunByEnd(var1, var3, obj));
      JsonObject var4 = var3[0];
      if (var4 == null) {
         return null;
      } else {
         var4.remove("seen");
         if (var4.has("events") && var4.get("events").isJsonArray()) {
            var4.add("events", capEvents(var4.getAsJsonArray("events"), 3000));
         }

         JsonObject var5 = new JsonObject();
         var5.add("run", var4);
         return var5;
      }
   }

   private static JsonObject loadAllRunsWithPaths() {
      ArrayDeque<JsonObject> var0 = new ArrayDeque<>();
      int[] var1 = new int[]{0};
      streamRuns(obj -> lambdaCollectRawRun(var1, var0, obj));
      HashSet var2 = new HashSet();
      long var3 = 0L;
      JsonArray var5 = new JsonArray();

      for (JsonObject var7 : var0) {
         if (var7.has("seen") && var7.get("seen").isJsonArray()) {
            for (JsonElement var9 : var7.getAsJsonArray("seen")) {
               if (var9.isJsonArray() && var9.getAsJsonArray().size() >= 2) {
                  JsonArray var10 = var9.getAsJsonArray();
                  var2.add((long)var10.get(0).getAsInt() << 32 | var10.get(1).getAsInt() & 4294967295L);
               }
            }
         } else if (var7.has("chunks")) {
            var3 += var7.get("chunks").getAsLong();
         }

         JsonObject var14 = summarizeRun(var7);
         var14.add("path", downsamplePath(var7.has("path") && var7.get("path").isJsonArray() ? var7.getAsJsonArray("path") : new JsonArray(), 400));
         JsonArray var15 = new JsonArray();
         if (var7.has("events") && var7.get("events").isJsonArray()) {
            for (JsonElement var11 : var7.getAsJsonArray("events")) {
               if (var15.size() >= 40) {
                  break;
               }

               if (var11.isJsonObject() && var11.getAsJsonObject().has("k") && PRIORITY_EVENT_KINDS.contains(var11.getAsJsonObject().get("k").getAsString())) {
                  var15.add(var11);
               }
            }
         }

         var14.add("events", var15);
         var5.add(var14);
      }

      JsonObject var12 = new JsonObject();
      var12.addProperty("chunks", var2.size() + var3);
      JsonObject var13 = new JsonObject();
      var13.add("runs", var5);
      var13.add("totals", var12);
      var13.addProperty("more", var1[0] > 100);
      return var13;
   }

   private static JsonArray capEvents(JsonArray var0, int var1) {
      if (var0.size() <= var1) {
         return var0;
      } else {
         JsonArray var2 = new JsonArray();

         for (JsonElement var4 : var0) {
            if (var2.size() >= var1) {
               break;
            }

            if (var4.isJsonObject() && var4.getAsJsonObject().has("k") && PRIORITY_EVENT_KINDS.contains(var4.getAsJsonObject().get("k").getAsString())) {
               var2.add(var4);
            }
         }

         for (JsonElement var6 : var0) {
            if (var2.size() >= var1) {
               break;
            }

            if (!var6.isJsonObject() || !var6.getAsJsonObject().has("k") || !PRIORITY_EVENT_KINDS.contains(var6.getAsJsonObject().get("k").getAsString())) {
               var2.add(var6);
            }
         }

         return var2;
      }
   }

   private static JsonArray downsamplePath(JsonArray var0, int var1) {
      int var2 = var0.size();
      if (var2 <= var1) {
         return var0;
      } else {
         int var3 = (var2 + var1 - 1) / var1;
         JsonArray var4 = new JsonArray();
         byte var5 = 0;

         for (int var6 = 0; var6 < var2; var6++) {
            JsonElement var7 = var0.get(var6);
            if (var7.isJsonArray() && var7.getAsJsonArray().size() >= 4) {
               JsonArray var8 = var7.getAsJsonArray();
               if ((var8.get(2).getAsInt() & 8) != 0) {
                  var5 = 1;
               }

               if (var6 % var3 == 0 || var6 == var2 - 1) {
                  JsonArray var9 = new JsonArray();
                  var9.add(var8.get(0).getAsInt());
                  var9.add(var8.get(1).getAsInt());
                  var9.add(var8.get(2).getAsInt() & 7 | (var5 != 0 && var4.size() > 0 ? 8 : 0));
                  var9.add(var8.get(3).getAsInt());
                  var4.add(var9);
                  var5 = 0;
               }
            }
         }

         return var4;
      }
   }

   private static void lambdaCollectRawRun(int[] var0, ArrayDeque var1, JsonObject var2) {
      var0[0]++;
      var1.addLast(var2);
      if (var1.size() > 100) {
         var1.removeFirst();
      }
   }

   private static void lambdaMatchRunByEnd(long var0, JsonObject[] var2, JsonObject var3) {
      if (var3.get("end").getAsLong() == var0) {
         var2[0] = var3;
      }
   }

   private static void lambdaCollectRunSummary(int[] var0, ArrayDeque var1, JsonObject var2) {
      var0[0]++;
      var1.addLast(summarizeRun(var2));
      if (var1.size() > 200) {
         var1.removeFirst();
      }
   }
}
