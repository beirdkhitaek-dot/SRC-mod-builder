package com.petey.paid.dashboard;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class DashboardStats {
   private static final Logger LOGGER = LoggerFactory.getLogger("Petey+");
   long flyTicks;
   long digTicks;
   long tunnels;
   long bases;
   long deaths;
   long totemsPopped;
   long rockets;
   long buys;
   double blocksFlown;
   double moneySpent;

   void add(DashboardStats var1) {
      this.flyTicks = this.flyTicks + var1.flyTicks;
      this.digTicks = this.digTicks + var1.digTicks;
      this.tunnels = this.tunnels + var1.tunnels;
      this.bases = this.bases + var1.bases;
      this.deaths = this.deaths + var1.deaths;
      this.totemsPopped = this.totemsPopped + var1.totemsPopped;
      this.rockets = this.rockets + var1.rockets;
      this.buys = this.buys + var1.buys;
      this.blocksFlown = this.blocksFlown + var1.blocksFlown;
      this.moneySpent = this.moneySpent + var1.moneySpent;
   }

   JsonObject toSummaryJson() {
      JsonObject var1 = new JsonObject();
      var1.addProperty("flySeconds", this.flyTicks / 20L);
      var1.addProperty("digSeconds", this.digTicks / 20L);
      var1.addProperty("blocksFlown", Math.round(this.blocksFlown));
      var1.addProperty("tunnels", this.tunnels);
      var1.addProperty("bases", this.bases);
      var1.addProperty("deaths", this.deaths);
      var1.addProperty("totemsPopped", this.totemsPopped);
      var1.addProperty("rockets", this.rockets);
      var1.addProperty("moneySpent", Math.round(this.moneySpent));
      var1.addProperty("buys", this.buys);
      return var1;
   }

   static Path statsFilePath() {
      return FabricLoader.getInstance().getConfigDir().resolve("petey-paid").resolve("tunnelfly-stats.json");
   }

   static DashboardStats load() {
      DashboardStats var0 = new DashboardStats();
      Path var1 = statsFilePath();
      if (!Files.isRegularFile(var1)) {
         return var0;
      } else {
         try {
            JsonObject var2 = JsonParser.parseString(Files.readString(var1, StandardCharsets.UTF_8)).getAsJsonObject();
            var0.flyTicks = var2.has("flyTicks") ? var2.get("flyTicks").getAsLong() : 0L;
            var0.digTicks = var2.has("digTicks") ? var2.get("digTicks").getAsLong() : 0L;
            var0.blocksFlown = var2.has("blocksFlown") ? var2.get("blocksFlown").getAsDouble() : 0.0;
            var0.tunnels = var2.has("tunnels") ? var2.get("tunnels").getAsLong() : 0L;
            var0.bases = var2.has("bases") ? var2.get("bases").getAsLong() : 0L;
            var0.deaths = var2.has("deaths") ? var2.get("deaths").getAsLong() : 0L;
            var0.totemsPopped = var2.has("totemsPopped") ? var2.get("totemsPopped").getAsLong() : 0L;
            var0.rockets = var2.has("rockets") ? var2.get("rockets").getAsLong() : 0L;
            var0.moneySpent = var2.has("moneySpent") ? var2.get("moneySpent").getAsDouble() : 0.0;
            var0.buys = var2.has("buys") ? var2.get("buys").getAsLong() : 0L;
         } catch (Exception var3) {
            LOGGER.warn("[TunnelFly Dashboard] could not read {}: {}", var1, var3.toString());
         }

         return var0;
      }
   }

   void save() {
      Path var1 = statsFilePath();
      JsonObject var2 = new JsonObject();
      var2.addProperty("version", 1);
      var2.addProperty("flyTicks", this.flyTicks);
      var2.addProperty("digTicks", this.digTicks);
      var2.addProperty("blocksFlown", this.blocksFlown);
      var2.addProperty("tunnels", this.tunnels);
      var2.addProperty("bases", this.bases);
      var2.addProperty("deaths", this.deaths);
      var2.addProperty("totemsPopped", this.totemsPopped);
      var2.addProperty("rockets", this.rockets);
      var2.addProperty("moneySpent", this.moneySpent);
      var2.addProperty("buys", this.buys);

      try {
         Files.createDirectories(var1.getParent());
         String var4 = String.valueOf(var1.getFileName());
         Path var3 = var1.resolveSibling(var4 + ".tmp");
         Files.writeString(var3, var2.toString(), StandardCharsets.UTF_8);
         Files.move(var3, var1, StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var5) {
         LOGGER.warn("[TunnelFly Dashboard] could not save {}: {}", var1, var5.toString());
      }
   }
}
