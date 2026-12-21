package dev.ferroe.module.modules.misc;

import com.google.common.collect.LinkedHashMultimap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.StringSetting;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;

public class SkinProtectModule extends Module {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
   public final StringSetting ign = (StringSetting)this.addSetting(new StringSetting("Skin IGN", "Username whose skin is applied", "Player", 16, "Player"));
   public final ModeSetting applyTo = (ModeSetting)this.addSetting(new ModeSetting("Apply To", "Whose skin gets replaced", "Everyone", new String[]{"Everyone", "Others", "Self"}));
   private volatile PlayerSkin replacement;
   private volatile String fetchedFor = "";
   private volatile boolean fetching;

   public SkinProtectModule() {
      super("Skin Protect", "Replaces skins so clips can't dox skins", Category.MISC);
   }

   /** Bump legacy demo IGN default to Player. */
   public void migrateLegacyDefaults() {
      String cur = this.ign.get();
      if ("67skibidi".equalsIgnoreCase(cur) || cur == null || cur.isBlank()) {
         this.ign.set("Player");
      }
   }

   protected void onEnable() {
      // Force a fresh resolve when toggled on so the skin shows immediately.
      this.fetchedFor = "";
      this.ensureFetched();
   }

   public void onTick() {
      this.ensureFetched();
   }

   public PlayerSkin replacementSkin() {
      return this.replacement;
   }

   public boolean shouldReplace(UUID uuid) {
      if (uuid == null) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      UUID self = mc.player == null ? null : mc.player.getUUID();
      if (this.applyTo.is("Everyone")) {
         return true;
      }
      if (this.applyTo.is("Self")) {
         return self != null && self.equals(uuid);
      }
      return self == null || !self.equals(uuid);
   }

   private void ensureFetched() {
      String want = ((String)this.ign.get()).trim();
      if (want.isEmpty() || this.fetching) {
         return;
      }
      if (want.equalsIgnoreCase(this.fetchedFor) && this.replacement != null) {
         return;
      }
      this.fetching = true;
      final String target = want;
      CompletableFuture.runAsync(() -> this.resolve(target));
   }

   private void resolve(String username) {
      try {
         JsonObject profile = getJson("https://api.mojang.com/users/profiles/minecraft/" + username);
         if (profile == null || !profile.has("id")) {
            FerroeClient.LOGGER.warn("[SkinProtect] Unknown username: {}", username);
            this.fetchedFor = "";
            this.fetching = false;
            return;
         }

         UUID uuid = dashify(profile.get("id").getAsString());
         String name = profile.has("name") ? profile.get("name").getAsString() : username;
         JsonObject full = getJson("https://sessionserver.mojang.com/session/minecraft/profile/"
               + uuid.toString().replace("-", "") + "?unsigned=false");
         if (full == null || !full.has("properties")) {
            FerroeClient.LOGGER.warn("[SkinProtect] No profile textures for {}", username);
            this.fetchedFor = "";
            this.fetching = false;
            return;
         }

         LinkedHashMultimap<String, Property> props = LinkedHashMultimap.create();
         for (JsonElement el : full.getAsJsonArray("properties")) {
            JsonObject prop = el.getAsJsonObject();
            if ("textures".equals(prop.get("name").getAsString())) {
               String value = prop.get("value").getAsString();
               String signature = prop.has("signature") ? prop.get("signature").getAsString() : null;
               props.put("textures", signature == null
                     ? new Property("textures", value)
                     : new Property("textures", value, signature));
            }
         }

         GameProfile gameProfile = new GameProfile(uuid, name, new PropertyMap(props));
         Minecraft.getInstance().getSkinManager().get(gameProfile).whenComplete((opt, err) -> {
            try {
               if (err != null) {
                  FerroeClient.LOGGER.warn("[SkinProtect] Skin load error for {}: {}", name, err.toString());
                  this.fetchedFor = "";
                  return;
               }
               if (opt != null && opt.isPresent()) {
                  this.replacement = opt.get();
                  this.fetchedFor = username;
                  FerroeClient.LOGGER.info("[SkinProtect] Loaded skin for {}", name);
               } else {
                  FerroeClient.LOGGER.warn("[SkinProtect] Could not load skin texture for {}", name);
                  this.fetchedFor = "";
               }
            } finally {
               this.fetching = false;
            }
         });
      } catch (Exception e) {
         FerroeClient.LOGGER.warn("[SkinProtect] Failed to fetch skin for {}: {}", username, e.toString());
         this.fetchedFor = "";
         this.fetching = false;
      }
   }

   private static JsonObject getJson(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(8L))
            .header("Accept", "application/json")
            .GET()
            .build();
      HttpResponse<String> response = HTTP.send(request, BodyHandlers.ofString());
      return response.statusCode() == 200 && response.body() != null && !response.body().isBlank()
            ? JsonParser.parseString(response.body()).getAsJsonObject()
            : null;
   }

   private static UUID dashify(String undashed) {
      return UUID.fromString(undashed.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
   }
}
