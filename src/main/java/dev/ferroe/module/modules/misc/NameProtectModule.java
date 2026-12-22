package dev.ferroe.module.modules.misc;

import com.mojang.authlib.GameProfile;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.StringSetting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.contents.PlainTextContents;

public class NameProtectModule extends Module {
   public final StringSetting ownName = (StringSetting)this.addSetting(new StringSetting("Your Alias", "What your own name is replaced with", "Player", 16, "Player"));
   public final ModeSetting style = (ModeSetting)this.addSetting(new ModeSetting("Others", "How other players' names are replaced", "Aliases", new String[]{"Aliases", "Blank", "Player #"}));
   public final BooleanSetting selfOnly = (BooleanSetting)this.addSetting(new BooleanSetting("Self Only", "Only hide your own name, leave others alone", true));
   private static final int SEEN_CAP = 256;
   private final LinkedHashMap<String, String> seen = new LinkedHashMap<>(16, 0.75F, true) {
      protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
         return this.size() > 256;
      }
   };
   private String cacheSig = null;
   private Map<String, String> cachedTargets = Map.of();
   private Pattern cachedPattern = null;
   private net.minecraft.client.multiplayer.ClientPacketListener lastConnection = null;

   public NameProtectModule() {
      super("Name Protect", "Hides player names in clips", Category.MISC);
   }

   /** Remember a real username so later rewrites can alias it everywhere. */
   public void rememberName(String realName) {
      if (realName == null || realName.isEmpty()) {
         return;
      }
      this.seen.put(realName.toLowerCase(Locale.ROOT), realName);
      this.cacheSig = null;
   }

   private String selfName() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player != null) {
         String fromProfile = profileName(mc.player.getGameProfile());
         if (fromProfile != null && !fromProfile.isEmpty()) {
            return fromProfile;
         }
      }

      try {
         String session = mc.getUser().getName();
         return session != null && !session.isEmpty() ? session : null;
      } catch (Throwable ignored) {
         return null;
      }
   }

   private static String profileName(GameProfile profile) {
      if (profile == null) {
         return null;
      }
      String name = profile.name();
      return name != null && !name.isEmpty() ? name : null;
   }

   private boolean isSelf(String realName) {
      String self = this.selfName();
      return self != null && self.equalsIgnoreCase(realName);
   }

   public String styledFor(String realName) {
      if (!this.isSelf(realName)) {
         if (this.style.is("Blank")) {
            return "";
         } else if (this.style.is("Player #")) {
            int var10000 = Math.floorMod(realName.toLowerCase(Locale.ROOT).hashCode(), 99);
            return "Player " + (var10000 + 1);
         } else {
            return "Player";
         }
      } else {
         String alias = (String)this.ownName.get();
         return alias != null && !alias.isBlank() ? alias : "Player";
      }
   }

   /** Bump legacy "You" default to "Player". */
   public void migrateLegacyDefaults() {
      if ("You".equals(this.ownName.get())) {
         this.ownName.set("Player");
      }
   }

   private Map buildTargets() {
      Map<String, String> map = new LinkedHashMap<>();
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      net.minecraft.client.multiplayer.ClientPacketListener connection = mc.getConnection();
      if (connection != this.lastConnection) {
         this.seen.clear();
         this.lastConnection = connection;
      }

      String self = this.selfName();
      if (self != null && !self.isEmpty()) {
         this.seen.put(self.toLowerCase(Locale.ROOT), self);
         map.put(self, this.styledFor(self));
      }

      boolean others = !(Boolean)this.selfOnly.get();
      if (connection != null) {
         for(net.minecraft.client.multiplayer.PlayerInfo info : connection.getOnlinePlayers()) {
            GameProfile profile = info.getProfile();
            String name = profileName(profile);
            if (name != null && !name.isEmpty()) {
               this.seen.put(name.toLowerCase(Locale.ROOT), name);
               if (others) {
                  map.putIfAbsent(name, this.styledFor(name));
               }
            }
         }
      }

      if (others) {
         for(String name : new ArrayList<>(this.seen.values())) {
            map.putIfAbsent(name, this.styledFor(name));
         }
      }

      map.entrySet().removeIf((e) -> ((String)e.getKey()).equalsIgnoreCase((String)e.getValue()));
      return map;
   }

   private void ensureCache() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      int tick = mc.player == null ? -1 : mc.player.tickCount;
      int online = mc.getConnection() == null ? 0 : mc.getConnection().getOnlinePlayers().size();
      String self = this.selfName();
      String sig = tick + "|" + online + "|" + String.valueOf(self) + "|" + String.valueOf(this.selfOnly.get()) + "|" + (String)this.style.get() + "|" + (String)this.ownName.get();
      if (!sig.equals(this.cacheSig)) {
         this.cacheSig = sig;
         this.cachedTargets = this.buildTargets();
         this.cachedPattern = buildPattern(this.cachedTargets);
      }
   }

   private static Pattern buildPattern(Map<String, String> targets) {
      if (targets.isEmpty()) {
         return null;
      } else {
         List<String> names = new ArrayList(targets.keySet());
         names.sort((a, b) -> Integer.compare(b.length(), a.length()));
         StringBuilder sb = new StringBuilder("(?i)(?<![A-Za-z0-9_])(");

         for(int i = 0; i < names.size(); ++i) {
            if (i > 0) {
               sb.append('|');
            }

            sb.append(Pattern.quote((String)names.get(i)));
         }

         sb.append(")(?![A-Za-z0-9_])");
         return Pattern.compile(sb.toString());
      }
   }

   public String replacementForDisplay(String display) {
      if (display != null && !display.isEmpty()) {
         this.ensureCache();
         if (this.cachedPattern == null) {
            return null;
         } else {
            String replaced = this.replaceNames(display);
            return replaced.equals(display) ? null : replaced;
         }
      } else {
         return null;
      }
   }

   public net.minecraft.network.chat.Component censorChat(net.minecraft.network.chat.Component input) {
      if (input == null) {
         return null;
      } else {
         this.ensureCache();
         if (this.cachedPattern == null) {
            return input;
         } else {
            net.minecraft.network.chat.Component rewritten = this.rewrite(input);
            String flat = rewritten.getString();
            String replaced = this.replaceNames(flat);
            return replaced.equals(flat) ? rewritten : net.minecraft.network.chat.Component.literal(replaced).setStyle(rewritten.getStyle());
         }
      }
   }

   private net.minecraft.network.chat.Component rewrite(net.minecraft.network.chat.Component c) {
      net.minecraft.network.chat.ComponentContents contents = c.getContents();
      net.minecraft.network.chat.MutableComponent result;
      if (contents instanceof net.minecraft.network.chat.contents.PlainTextContents ptc) {
         result = net.minecraft.network.chat.MutableComponent.create(net.minecraft.network.chat.contents.PlainTextContents.create(this.replaceNames(ptc.text())));
      } else if (contents instanceof net.minecraft.network.chat.contents.TranslatableContents tc) {
         Object[] args = tc.getArgs();
         Object[] newArgs = new Object[args.length];

         for(int i = 0; i < args.length; ++i) {
            Object arg = args[i];
            if (arg instanceof net.minecraft.network.chat.Component ac) {
               newArgs[i] = this.rewrite(ac);
            } else if (arg instanceof String s) {
               newArgs[i] = this.replaceNames(s);
            } else {
               newArgs[i] = arg;
            }
         }

         result = net.minecraft.network.chat.MutableComponent.create(new net.minecraft.network.chat.contents.TranslatableContents(tc.getKey(), tc.getFallback(), newArgs));
      } else {
         result = net.minecraft.network.chat.MutableComponent.create(contents);
      }

      result.setStyle(c.getStyle());

      for(net.minecraft.network.chat.Component sibling : c.getSiblings()) {
         result.append(this.rewrite(sibling));
      }

      return result;
   }

   private String replaceNames(String text) {
      if (text != null && !text.isEmpty() && this.cachedPattern != null) {
         Matcher m = this.cachedPattern.matcher(text);
         if (!m.find()) {
            return text;
         } else {
            StringBuilder out = new StringBuilder(text.length());
            int last = 0;

            do {
               String matched = m.group(1);
               String alias = this.aliasFor(matched);
               out.append(text, last, m.start());
               out.append(alias != null ? alias : matched);
               last = m.end();
            } while(m.find());

            out.append(text, last, text.length());
            return out.toString();
         }
      } else {
         return text;
      }
   }

   private String aliasFor(String matched) {
      String direct = (String)this.cachedTargets.get(matched);
      if (direct != null) {
         return direct;
      } else {
         for(Map.Entry<String, String> e : this.cachedTargets.entrySet()) {
            if (((String)e.getKey()).equalsIgnoreCase(matched)) {
               return (String)e.getValue();
            }
         }

         return null;
      }
   }

   /**
    * Outbound chat/commands: turn displayed aliases back into real usernames so
    * {@code /msg Player …} reaches the right person. Real names pass through unchanged.
    */
   public String unprotectOutbound(String text) {
      if (text == null || text.isEmpty() || !this.isEnabled()) {
         return text;
      }
      this.ensureCache();
      String result = text;

      String self = this.selfName();
      String own = (String) this.ownName.get();
      if (self != null && own != null && !own.isBlank() && !own.equalsIgnoreCase(self)) {
         result = replaceAlias(result, own, self);
      }

      for (Map.Entry<String, String> entry : this.buildReverseMap().entrySet()) {
         result = replaceAlias(result, entry.getKey(), entry.getValue());
      }
      return result;
   }

   private static String replaceAlias(String text, String alias, String real) {
      if (alias == null || alias.isBlank() || real == null || real.isBlank()) {
         return text;
      }
      String quoted = Pattern.quote(alias);
      Pattern pattern = Pattern.compile(
            "(?i)(?<prefix>@|\")?(?<![A-Za-z0-9_])" + quoted + "(?![A-Za-z0-9_])");
      Matcher matcher = pattern.matcher(text);
      StringBuffer out = new StringBuffer(text.length());
      while (matcher.find()) {
         String prefix = matcher.group("prefix");
         matcher.appendReplacement(out, Matcher.quoteReplacement((prefix != null ? prefix : "") + real));
      }
      matcher.appendTail(out);
      return out.toString();
   }

   /** Alias → real, only when the alias uniquely maps to one player. */
   private Map<String, String> buildReverseMap() {
      Map<String, String> reverse = new LinkedHashMap<>();
      Map<String, Integer> counts = new LinkedHashMap<>();
      for (Map.Entry<String, String> e : this.cachedTargets.entrySet()) {
         String real = e.getKey();
         String alias = e.getValue();
         if (alias == null || alias.isBlank()) {
            continue;
         }
         String key = alias.toLowerCase(Locale.ROOT);
         counts.merge(key, 1, Integer::sum);
         reverse.put(key, real);
      }
      // Always map your configured alias → your real name (even if selfOnly).
      String self = this.selfName();
      String own = (String) this.ownName.get();
      if (self != null && own != null && !own.isBlank() && !own.equalsIgnoreCase(self)) {
         reverse.put(own.toLowerCase(Locale.ROOT), self);
         counts.put(own.toLowerCase(Locale.ROOT), 1);
      }
      // Drop ambiguous aliases (e.g. every other player → "Player").
      reverse.entrySet().removeIf(e -> counts.getOrDefault(e.getKey(), 0) > 1);
      // Restore unique casing keys as alias strings for quoting.
      Map<String, String> out = new LinkedHashMap<>();
      for (Map.Entry<String, String> e : reverse.entrySet()) {
         // Prefer the configured ownName casing / first seen alias casing.
         String aliasKey = e.getKey();
         String displayAlias = aliasKey;
         if (own != null && own.equalsIgnoreCase(aliasKey)) {
            displayAlias = own;
         } else {
            for (Map.Entry<String, String> t : this.cachedTargets.entrySet()) {
               if (t.getValue() != null && t.getValue().equalsIgnoreCase(aliasKey)) {
                  displayAlias = t.getValue();
                  break;
               }
            }
         }
         out.put(displayAlias, e.getValue());
      }
      return out;
   }
}
