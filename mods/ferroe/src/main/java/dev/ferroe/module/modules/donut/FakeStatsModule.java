package dev.ferroe.module.modules.donut;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.StringSetting;
import dev.ferroe.util.Amounts;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

public class FakeStatsModule extends Module {
   private static final String[] MONEY_KEYS = new String[]{"money", "balance", "coins", "cash", "$"};
   /** Donut icon rows often have no label text — only a glyph + value. */
   private static final Pattern HAS_VALUE = Pattern.compile(".*\\d.*");

   public final StringSetting money = (StringSetting) this.addSetting(new StringSetting("Money", "Your fake balance (1m, 67k, 250000). Wired to FakePay. Blank = off.", "1m", 32, "e.g. 1m, 250k"));
   public final StringSetting shards = (StringSetting) this.addSetting(new StringSetting("Shards", "Fake shard count. Blank = off.", "", 32, "e.g. 9,999"));
   public final StringSetting kills = (StringSetting) this.addSetting(new StringSetting("Kills", "Fake kill count. Blank = off.", "", 32, "e.g. 1,000"));
   public final StringSetting deaths = (StringSetting) this.addSetting(new StringSetting("Deaths", "Fake death count. Blank = off.", "", 32, "e.g. 0"));
   public final StringSetting playtime = (StringSetting) this.addSetting(new StringSetting("Playtime", "Fake playtime, any text. Blank = off.", "", 32, "e.g. 365d 12h"));
   public final BooleanSetting sidebar = (BooleanSetting) this.addSetting(new BooleanSetting("Sidebar", "Rewrite the server scoreboard (leaderboard) on the right.", true));
   public final BooleanSetting deductOnPay = (BooleanSetting) this.addSetting(new BooleanSetting("Deduct On Pay", "FakePay subtracts what you pay from Money.", true));

   private String lastMoneyText;
   private double liveBalance;
   private int widthStatRow;
   private int drawStatRow;

   public FakeStatsModule() {
      super("Fake Stats", "Fake balance + editable leaderboard, wired to FakePay", Category.DONUT);
   }

   protected void onEnable() {
      this.lastMoneyText = null;
      this.syncFromSetting();
   }

   private void syncFromSetting() {
      String text = (String) this.money.get();
      if (!Objects.equals(text, this.lastMoneyText)) {
         this.lastMoneyText = text;
         double parsed = Amounts.parse(text);
         this.liveBalance = Double.isNaN(parsed) ? 0.0 : Math.max(0.0, parsed);
      }
   }

   public double getLiveBalance() {
      this.syncFromSetting();
      return this.liveBalance;
   }

   public void deduct(double amount) {
      this.syncFromSetting();
      this.liveBalance = Math.max(0.0, this.liveBalance - Math.max(0.0, amount));
   }

   public void beginSidebar() {
      this.widthStatRow = 0;
      this.drawStatRow = 0;
   }

   public Component rewriteForWidth(Component comp) {
      return this.rewriteLine(comp, true);
   }

   public Component rewriteForDraw(Component comp) {
      return this.rewriteLine(comp, false);
   }

   private Component rewriteLine(Component comp, boolean widthPass) {
      if (!this.isEnabled() || !(Boolean) this.sidebar.get()) {
         return comp;
      }
      String text = stripCodes(comp.getString());
      if (text.isBlank()) {
         return comp;
      }
      return this.applyOverride(text.toLowerCase(Locale.ROOT), text, comp, widthPass);
   }

   private Component applyOverride(String lower, String raw, Component comp, boolean widthPass) {
      // Donut personal card uses icon glyphs with no "shards"/"kills" labels.
      // Match the five value rows in order: money → shards → kills → deaths → playtime.
      if (!looksLikeStatValue(raw)) {
         return comp;
      }
      int row = widthPass ? this.widthStatRow++ : this.drawStatRow++;
      return switch (row) {
         case 0 -> ((String) this.money.get()).isBlank()
               ? comp
               : Amounts.replaceNumberStyled(comp, Amounts.shortForm(this.getLiveBalance()));
         case 1 -> this.replaceIfSet(comp, (String) this.shards.get(), false);
         case 2 -> this.replaceIfSet(comp, (String) this.kills.get(), false);
         case 3 -> this.replaceIfSet(comp, (String) this.deaths.get(), false);
         case 4 -> this.replaceIfSet(comp, (String) this.playtime.get(), true);
         default -> comp;
      };
   }

   private Component replaceIfSet(Component comp, String setting, boolean playtimeStyle) {
      if (setting == null || setting.isBlank()) {
         return comp;
      }
      String value = setting.trim();
      return playtimeStyle ? Amounts.replaceValueStyled(comp, value) : Amounts.replaceNumberStyled(comp, value);
   }

   /**
    * DonutSMP below-name line on your own nametag (green {@code $} + balance).
    * Same formatting as the sidebar money row. Does not touch the tab list.
    */
   public Component rewriteBelowName(Component scoreText) {
      if (!this.isEnabled() || scoreText == null || ((String) this.money.get()).isBlank()) {
         return scoreText;
      }
      String lower = stripCodes(scoreText.getString()).toLowerCase(Locale.ROOT);
      if (!(lower.contains("$") || containsAny(lower, MONEY_KEYS))) {
         return scoreText;
      }
      return Amounts.replaceNumberStyled(scoreText, Amounts.shortForm(this.getLiveBalance()));
   }

   private static boolean looksLikeStatValue(String raw) {
      return raw != null && HAS_VALUE.matcher(raw).matches();
   }

   private static boolean containsAny(String haystack, String[] keys) {
      for (String k : keys) {
         if (haystack.contains(k)) {
            return true;
         }
      }
      return false;
   }

   private static String stripCodes(String s) {
      return s == null ? "" : s.replaceAll("(?i)\u00a7[0-9A-FK-OR]", "");
   }
}
