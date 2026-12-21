package dev.ferroe.module.modules.donut;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.StringSetting;
import dev.ferroe.util.Amounts;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.MutableComponent;

public class FakePayModule extends Module {
   /**
    * Single toggle in place of the old Check Balance. Named for what it does
    * rather than how: when Fake Stats is running, a pay is refused if the fake
    * balance cannot cover it, so the two modules tell the same story.
    */
   public final BooleanSetting matchBalance = addSetting(new BooleanSetting(
         "Match Fake Balance", "Refuse pays your Fake Stats balance cannot cover", true));

   /** Hijacked command, matching the server's. Not worth exposing. */
   private static final String COMMAND = "pay";
   /** Currency symbol shown in the confirmation. */
   private static final String CURRENCY = "$";
   private static final int WHITE = 16777215;
   private static final int RED = 16733525;
   /** DonutSMP lime green for the currency symbol. */
   private static final int CURRENCY_COLOR = 0x00FF00;

   public FakePayModule() {
      super("Fake Pay", "Fakes a /pay for clips \u2014 blocks the real command", Category.DONUT);
   }

   public boolean tryIntercept(String rawCommand) {
      if (this.isEnabled() && rawCommand != null) {
         String[] parts = rawCommand.trim().split("\\s+");
         if (parts.length == 0) {
            return false;
         } else {
            String name = parts[0];
            if (name.startsWith("/")) {
               name = name.substring(1);
            }

            String target = COMMAND;
            if (!target.isEmpty() && name.equalsIgnoreCase(target)) {
               this.handle(parts);
               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private void handle(String[] parts) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.player != null) {
         if (parts.length < 3) {
            this.show(mc, net.minecraft.network.chat.Component.literal("Usage: /" + parts[0] + " <player> <amount>").withColor(16733525));
            this.fail(mc);
         } else {
            String player = parts[1];
            double amount = Amounts.parse(parts[2]);
            if (!Double.isNaN(amount) && !(amount <= (double)0.0F)) {
               // Paying yourself is always refused, exactly as the real command does.
               if (player.equalsIgnoreCase(mc.player.getGameProfile().name())) {
                  this.show(mc, net.minecraft.network.chat.Component.literal("You can't pay yourself!").withColor(16733525));
                  this.fail(mc);
               } else {
                  FakeStatsModule stats = this.stats();
                  boolean useStats = stats != null && stats.isEnabled() && (Boolean)stats.deductOnPay.get();
                  if (useStats && (Boolean)this.matchBalance.get() && stats.getLiveBalance() < amount) {
                     this.show(mc, net.minecraft.network.chat.Component.literal("You don't have enough money!").withColor(16733525));
                     this.fail(mc);
                  } else {
                     if (useStats) {
                        stats.deduct(amount);
                     }

                     net.minecraft.network.chat.MutableComponent line = net.minecraft.network.chat.Component.empty()
                             .append(net.minecraft.network.chat.Component.literal("You paid " + player).withColor(16777215));
                     String symbol = CURRENCY;
                     int moneyColor = CURRENCY_COLOR;
                     if (!symbol.isEmpty()) {
                        // Match DonutSMP: " $ " then amount (lime $).
                        line.append(net.minecraft.network.chat.Component.literal(" " + symbol + " ").withColor(moneyColor))
                              .append(net.minecraft.network.chat.Component.literal(Amounts.shortForm(amount)).withColor(16777215));
                     } else {
                        line.append(net.minecraft.network.chat.Component.literal(" " + Amounts.shortForm(amount)).withColor(16777215));
                     }

                     this.show(mc, line);
                     this.succeed(mc);
                  }
               }
            } else {
               this.show(mc, net.minecraft.network.chat.Component.literal("Invalid amount: " + parts[2]).withColor(16733525));
               this.fail(mc);
            }
         }
      }
   }

   /** Confirmation goes to chat and the action bar, matching the real command. */
   private void show(net.minecraft.client.Minecraft mc, net.minecraft.network.chat.Component component) {
      if (mc.player != null) {
         mc.player.displayClientMessage(component, true);
         mc.player.displayClientMessage(component, false);
      }
   }

   private void succeed(net.minecraft.client.Minecraft mc) {
   }

   private void fail(net.minecraft.client.Minecraft mc) {
   }

   private FakeStatsModule stats() {
      ModuleManager modules = FerroeClient.modules();
      return modules == null ? null : modules.fakeStats;
   }
}
