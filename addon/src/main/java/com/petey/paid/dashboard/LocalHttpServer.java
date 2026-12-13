package com.petey.paid.dashboard;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;

final class LocalHttpServer {
   private final HttpServer httpServer;
   private final ExecutorService executor;
   private final LocalDashboardBridge listener;
   private final String authToken;
   private final byte[] authTokenAscii;
   private final int port;

   private LocalHttpServer(HttpServer var1, ExecutorService var2, LocalDashboardBridge var3, String var4) {
      this.httpServer = var1;
      this.executor = var2;
      this.listener = var3;
      this.authToken = var4;
      this.authTokenAscii = var4.getBytes(StandardCharsets.US_ASCII);
      this.port = var1.getAddress().getPort();
   }

   static LocalHttpServer start(LocalDashboardBridge var0) {
      try {
         byte[] var1 = new byte[32];
         new SecureRandom().nextBytes(var1);
         String var2 = Base64.getUrlEncoder().withoutPadding().encodeToString(var1);
         HttpServer var3 = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 16);
         ExecutorService var4 = Executors.newFixedThreadPool(2, LocalHttpServer::createServerThread);
         LocalHttpServer var5 = new LocalHttpServer(var3, var4, var0, var2);
         var3.createContext("/", var5::handleExchange);
         var3.setExecutor(var4);
         var3.start();
         return var5;
      } catch (IOException e) {
         throw new RuntimeException(e);
      }
   }

   int getPort() {
      return this.port;
   }

   String getBaseUrl() {
      String var1 = this.authToken;
      int var2 = this.port;
      return "http://127.0.0.1:" + var2 + "/" + var1 + "/";
   }

   void stop() {
      this.httpServer.stop(0);
      this.executor.shutdownNow();
   }

   private void handleExchange(HttpExchange var1) {
      try {
         try {
            Headers var2;
            label337: {
               var2 = var1.getRequestHeaders();
               String var3 = var2.getFirst("Host");
               if (var3 != null) {
                  int var18 = this.port;
                  if (var3.equals("127.0.0.1:" + var18)) {
                     break label337;
                  }

                  int var19 = this.port;
                  if (var3.equalsIgnoreCase("localhost:" + var19)) {
                     break label337;
                  }
               }

               sendResponse(var1, 403, "text/plain", "Forbidden");
               return;
            }

            String var4 = var2.getFirst("Origin");
            if (var4 != null) {
               int var20 = this.port;
               if (!var4.equals("http://127.0.0.1:" + var20)) {
                  int var21 = this.port;
                  if (!var4.equalsIgnoreCase("http://localhost:" + var21)) {
                     sendResponse(var1, 403, "text/plain", "Forbidden");
                     return;
                  }
               }
            }

            String var5 = var2.getFirst("Sec-Fetch-Site");
            if (var5 != null && !var5.equals("same-origin") && !var5.equals("none")) {
               sendResponse(var1, 403, "text/plain", "Forbidden");
               return;
            }

            String var6 = var1.getRequestURI().getRawPath();
            int var7 = var6.indexOf(47, 1);
            String var8 = var7 < 0 ? var6.substring(1) : var6.substring(1, var7);
            if (!MessageDigest.isEqual(var8.getBytes(StandardCharsets.US_ASCII), this.authTokenAscii)) {
               sendResponse(var1, 404, "text/plain", "Not found");
               return;
            }

            String var9 = var7 < 0 ? "" : var6.substring(var7);
            String var10 = var1.getRequestMethod().toUpperCase(Locale.ROOT);
            if (var9.isEmpty()) {
               Headers var10000 = var1.getResponseHeaders();
               String var22 = this.authToken;
               var10000.set("Location", "/" + var22 + "/");
               sendResponse(var1, 302, "text/plain", "");
               return;
            }

            switch (var9) {
               case "/":
                  if (var10.equals("GET")) {
                     sendResponse(var1, 200, "text/html", loadStaticResource("index.html"));
                     return;
                  }

                  sendResponse(var1, 405, "text/plain", "GET only");
                  return;
               case "/app.js":
                  if (var10.equals("GET")) {
                     sendResponse(var1, 200, "text/javascript", loadStaticResource("app.js"));
                     return;
                  }

                  sendResponse(var1, 405, "text/plain", "GET only");
                  return;
               case "/api/state":
                  if (var10.equals("GET")) {
                     sendResponse(var1, 200, "application/json", this.listener.getStateJson(4791531524141014819L));
                     return;
                  }

                  sendResponse(var1, 405, "text/plain", "GET only");
                  return;
               case "/api/settings":
                  if (var10.equals("GET")) {
                     sendResponse(var1, 200, "application/json", this.listener.getSettingsJson(-8496332599810310400L));
                     return;
                  }

                  sendResponse(var1, 405, "text/plain", "GET only");
                  return;
               case "/api/control":
               case "/api/setting":
                  JsonObject var13 = this.parseJsonRequest(var1);
                  if (var13 != null) {
                     String var14 = var9.equals("/api/control")
                        ? this.listener.handleControl(var13.has("action") ? var13.get("action").getAsString() : null, -7991416367505339305L)
                        : this.listener.handleSetSetting(var13.has("id") ? var13.get("id").getAsString() : null, var13.get("value"), 2829025627562069000L);
                     sendResponse(var1, 200, "application/json", var14);
                     return;
                  }

                  return;
               default:
                  sendResponse(var1, 404, "text/plain", "Not found");
            }
         } catch (Exception var27) {
            if (var27.getCause() instanceof TimeoutException) {
               sendErrorQuietly(var1, 503, "{\"ok\":false,\"message\":\"The game didn't answer (busy or loading).\"}");
            } else {
               sendErrorQuietly(var1, 500, "{\"ok\":false,\"message\":\"Something went wrong.\"}");
            }
         }
      } finally {
         var1.close();
      }
   }

   private JsonObject parseJsonRequest(HttpExchange var1) throws IOException {
      if (!var1.getRequestMethod().equalsIgnoreCase("POST")) {
         sendResponse(var1, 405, "text/plain", "POST only");
         return null;
      } else {
         String var2 = var1.getRequestHeaders().getFirst("Content-Type");
         if (var2 != null && var2.toLowerCase(Locale.ROOT).startsWith("application/json")) {
            byte[] var3;
            try (InputStream var4 = var1.getRequestBody()) {
               var3 = var4.readNBytes(65537);
            }

            if (var3.length > 65536) {
               sendResponse(var1, 413, "text/plain", "Too big");
               return null;
            } else {
               try {
                  JsonElement var10 = JsonParser.parseString(new String(var3, StandardCharsets.UTF_8));
                  if (var10.isJsonObject()) {
                     return var10.getAsJsonObject();
                  }
               } catch (RuntimeException var8) {
               }

               sendResponse(var1, 400, "application/json", "{\"ok\":false,\"message\":\"Not JSON.\"}");
               return null;
            }
         } else {
            sendResponse(var1, 415, "text/plain", "JSON only");
            return null;
         }
      }
   }

   private static String loadStaticResource(String var0) throws IOException {
      String var2;
      try (InputStream var1 = LocalHttpServer.class.getResourceAsStream("/petey-paid/dashboard/" + var0)) {
         if (var1 == null) {
            throw new IOException("missing " + var0);
         }

         var2 = new String(var1.readAllBytes(), StandardCharsets.UTF_8);
      }

      return var2;
   }

   private static void sendResponse(HttpExchange var0, int var1, String var2, String var3) throws IOException {
      byte[] var4 = var3.getBytes(StandardCharsets.UTF_8);
      Headers var5 = var0.getResponseHeaders();
      var5.set("Content-Type", var2 + "; charset=utf-8");
      var5.set("Cache-Control", "no-store");
      var5.set("X-Content-Type-Options", "nosniff");
      var5.set("Referrer-Policy", "no-referrer");
      var5.set("X-Frame-Options", "DENY");
      var5.set(
         "Content-Security-Policy",
         "default-src 'none'; script-src 'self'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
      );
      var0.sendResponseHeaders(var1, var4.length == 0 ? -1L : var4.length);
      if (var4.length > 0) {
         try (OutputStream var6 = var0.getResponseBody()) {
            var6.write(var4);
         }
      }
   }

   private static void sendErrorQuietly(HttpExchange var0, int var1, String var2) {
      try {
         sendResponse(var0, var1, "application/json", var2);
      } catch (RuntimeException | IOException var4) {
      }
   }

   private static Thread createServerThread(Runnable var0) {
      Thread var1 = new Thread(var0, "TunnelFly Dashboard");
      var1.setDaemon(true);
      return var1;
   }
}
