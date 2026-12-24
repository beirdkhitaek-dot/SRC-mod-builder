package com.petey.addon.staff;

import com.petey.core.event.impl.Render2DEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.ColorHelper;

public final class StaffToastHud {
   private static final Deque<StaffEvent> activeEvents = new ArrayDeque<>();

   private StaffToastHud() {
   }

   public static void register() {
      Render2DEvent.TYPE.listen(StaffToastHud.class, StaffToastHud::onRender2D);
   }

   public static synchronized void pushEvent(String var0, String var1, int var2) {
      if (var0 != null && var1 != null) {
         activeEvents.addLast(new StaffEvent(var0, var1, var2, System.nanoTime()));

         while (activeEvents.size() > 3) {
            activeEvents.removeFirst();
         }
      }
   }

   public static synchronized void clear() {
      activeEvents.clear();
   }

   private static synchronized void renderToasts(DrawContext var0) {
      MinecraftClient var1 = MinecraftClient.getInstance();
      if (!activeEvents.isEmpty()) {
         if (var1.world != null && !var1.options.hudHidden) {
            TextRenderer var2 = var1.textRenderer;
            float var3 = 5.65F;
            long var4 = System.nanoTime();
            activeEvents.removeIf(e -> isExpired(var4, var3, e));
            byte var6 = 30;

            for (StaffEvent var8 : activeEvents) {
               float var9 = (float)(var4 - var8.startNanos()) / 1.0E9F;
               float var10 = Math.min(1.0F, var9 / 0.35F);
               float var11 = 1.0F - (1.0F - var10) * (1.0F - var10);
               float var12 = var9 <= 4.85F ? 1.0F : Math.max(0.0F, (var3 - var9) / 0.8F);
               int var13 = Math.round(Math.min(1.0F, var12) * 255.0F);
               if (var13 <= 6) {
                  var6 += 21;
               } else {
                  Text var14 = DonutRanks.styled(var8.name());
                  MutableText var15 = Text.literal(" moved into ");
                  MutableText var16 = Text.literal(var8.region());
                  int var17 = var2.getWidth(var14) + var2.getWidth(var15) + var2.getWidth(var16);
                  int var18 = 22 + var17;
                  int var20 = (var0.getScaledWindowWidth() - var18) / 2;
                  int var21 = Math.round(var6 - (1.0F - var11) * 28);
                  var0.fill(var20, var21, var20 + var18, var21 + 18, ColorHelper.withAlpha(Math.round(var13 * 0.82F), 1052692));
                  var0.fill(var20, var21, var20 + 2, var21 + 18, ColorHelper.withAlpha(var13, 16756810));
                  PlayerSkinDrawer.draw(var0, DonutRanks.skin(var8.name()), var20 + 4 + 2, var21 + 4, 10, ColorHelper.withAlpha(var13, 16777215));
                  int var22 = var20 + 4 + 2 + 10 + 4;
                  int var23 = var21 + 4 + (10 - 9) / 2 + 1;
                  var0.drawText(var2, var14, var22, var23, ColorHelper.withAlpha(var13, 16777215), true);
                  var22 += var2.getWidth(var14);
                  var0.drawText(var2, var15, var22, var23, ColorHelper.withAlpha(var13, 12173000), true);
                  var22 += var2.getWidth(var15);
                  var0.drawText(var2, var16, var22, var23, ColorHelper.withAlpha(var13, var8.regionColor() & 16777215), true);
                  var6 += 21;
               }
            }
         } else {
            activeEvents.clear();
         }
      }
   }

   private static boolean isExpired(long var0, float var2, StaffEvent var3) {
      return ((float)(var0 - var3.startNanos()) / 1.0E9F >= var2);
   }

   private static void onRender2D(Render2DEvent var0) {
      renderToasts(var0.graphics);
   }

   private static final float SLIDE_IN_SECONDS = 0.35F;
   private static final float HOLD_SECONDS = 4.5F;
   private static final float FADE_OUT_SECONDS = 0.8F;
}
