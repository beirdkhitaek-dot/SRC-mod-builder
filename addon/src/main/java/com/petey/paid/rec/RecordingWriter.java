package com.petey.paid.rec;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

final class RecordingWriter {
   private static final DateTimeFormatter SESSION_ID_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
   private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();
   final Path sessionDir;
   final String sessionId;
   final long startEpochMs = System.currentTimeMillis();
   final long startNano = System.nanoTime();
   final RecordingStreamWriter packetsStream;
   final RecordingStreamWriter stateStream;
   final RecordingStreamWriter inputStream;
   final RecordingStreamWriter screensStream;
   final JsonObject sessionMetadata;
   private final JsonObject packetTable;
   private final List<JsonObject> phaseTimeline = new ArrayList<>();
   private final List<String> warnings = new ArrayList<>();
   volatile boolean finalized;

   RecordingWriter(Path var1, JsonObject var2, JsonObject var3) throws IOException {
      String var10001 = SESSION_ID_TIME_FORMAT.format(Instant.ofEpochMilli(this.startEpochMs));
      String var4 = String.format("%04x", ThreadLocalRandom.current().nextInt(65536));
      String var5 = var10001;
      this.sessionId = var5 + "-" + var4;
      this.sessionDir = var1.resolve(this.sessionId);
      Files.createDirectories(this.sessionDir);
      this.sessionMetadata = var2;
      this.packetTable = var3;
      this.packetsStream = new RecordingStreamWriter(this.sessionDir.resolve("packets.bin.zst"), 1, "petey-rec-packets");
      this.stateStream = new RecordingStreamWriter(this.sessionDir.resolve("state.bin.zst"), 2, "petey-rec-state");
      this.inputStream = new RecordingStreamWriter(this.sessionDir.resolve("input.bin.zst"), 3, "petey-rec-input");
      this.screensStream = new RecordingStreamWriter(this.sessionDir.resolve("screens.bin.zst"), 4, "petey-rec-screens");
      this.writeManifest(false);
   }

   synchronized void recordPhaseTransition(long var1, long var3, long var5, int var7, int var8, String var9) {
      JsonObject var10 = new JsonObject();
      var10.addProperty("seq", var1);
      var10.addProperty("epoch_ms", var3);
      var10.addProperty("nano", var5);
      var10.addProperty("tick", var7);
      var10.addProperty("direction", var8 == 1 ? "serverbound" : "clientbound");
      var10.addProperty("phase", var9);
      if (this.phaseTimeline.size() < 10000) {
         this.phaseTimeline.add(var10);
      }
   }

   synchronized void addWarning(String var1) {
      if (this.warnings.size() < 1000) {
         this.warnings.add(var1);
      }
   }

   void close() {
      this.packetsStream.close();
      this.stateStream.close();
      this.inputStream.close();
      this.screensStream.close();

      try {
         this.writeManifest(true);
      } catch (IOException var2) {
      }
   }

   long totalFileBytes() {
      return this.packetsStream.getFileBytes() + this.stateStream.getFileBytes() + this.inputStream.getFileBytes() + this.screensStream.getFileBytes();
   }

   synchronized void writeManifest(boolean var1) throws IOException {
      JsonObject var2 = new JsonObject();
      var2.addProperty("format", "donutlog2");
      var2.addProperty("format_version", 1);
      var2.addProperty("source", "petey-plus-tunnelfly");
      var2.addProperty("recorder_version", 1);
      var2.addProperty("block_codec", "deflate (codec 2)");
      var2.addProperty("session_id", this.sessionId);
      var2.addProperty("instance", "tunnelfly");
      var2.addProperty("instance_display_name", "TunnelFly run");

      for (String var4 : this.sessionMetadata.keySet()) {
         var2.add(var4, this.sessionMetadata.get(var4));
      }

      var2.addProperty("zstd_level", 0);
      var2.addProperty("start_epoch_ms", this.startEpochMs);
      var2.addProperty("start_utc", Instant.ofEpochMilli(this.startEpochMs).toString());
      var2.addProperty("start_nano", this.startNano);
      if (var1) {
         long var9 = System.currentTimeMillis();
         var2.addProperty("end_epoch_ms", var9);
         var2.addProperty("end_utc", Instant.ofEpochMilli(var9).toString());
         var2.addProperty("duration_ms", var9 - this.startEpochMs);
      }

      JsonArray var10 = new JsonArray();

      for (JsonObject var5 : this.phaseTimeline) {
         var10.add(var5);
      }

      var2.add("phase_timeline", var10);
      var2.add("packet_table", this.packetTable);
      int var12 = 0;

      for (String var6 : this.packetTable.keySet()) {
         for (String var8 : this.packetTable.getAsJsonObject(var6).keySet()) {
            var12 += this.packetTable.getAsJsonObject(var6).getAsJsonObject(var8).size();
         }
      }

      var2.addProperty("packet_table_entries", var12);
      JsonObject var14 = new JsonObject();
      var14.add("packets.bin.zst", serializeStreamStats(this.packetsStream));
      var14.add("state.bin.zst", serializeStreamStats(this.stateStream));
      var14.add("input.bin.zst", serializeStreamStats(this.inputStream));
      var14.add("screens.bin.zst", serializeStreamStats(this.screensStream));
      var2.add("streams", var14);
      JsonArray var15 = new JsonArray();

      for (String var18 : this.warnings) {
         var15.add(var18);
      }

      var2.add("warnings", var15);
      var2.addProperty("degraded", this.packetsStream.getDroppedCount() + this.stateStream.getDroppedCount() > 0L);
      var2.addProperty("complete", var1);
      Path var17 = this.sessionDir.resolve("manifest.json.tmp");
      Files.writeString(var17, PRETTY_GSON.toJson(var2), StandardCharsets.UTF_8);
      Files.move(var17, this.sessionDir.resolve("manifest.json"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
   }

   private static JsonObject serializeStreamStats(RecordingStreamWriter var0) {
      JsonObject var1 = new JsonObject();
      var1.addProperty("records", var0.getRecordCount());
      var1.addProperty("raw_bytes", var0.getRawBytes());
      var1.addProperty("file_bytes", var0.getFileBytes());
      var1.addProperty("dropped_records", var0.getDroppedCount());
      IOException var2 = var0.getIoError();
      var1.addProperty("io_error", var2 == null ? null : var2.toString());
      return var1;
   }
}
