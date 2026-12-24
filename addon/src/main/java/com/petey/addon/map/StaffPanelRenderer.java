package com.petey.addon.map;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class StaffPanelRenderer {
   private static final float MIN_PANEL_WIDTH = 150.0F;

   private static int withAlpha(int var0, float var1) {
      return Math.round(Math.max(0.0F, Math.min(1.0F, var1)) * 255.0F) << 24 | var0 & 16777215;
   }

   private StaffPanelRenderer() {
   }

   private static Map<String, StaffRegionRow> groupByRegion(StaffPanelModel var0) {
      LinkedHashMap<String, StaffRegionRow> var1 = new LinkedHashMap<>();

      for (int var2 = 0; var2 < ((String[])DonutRegions.NAMES).length; var2++) {
         for (StaffEntry var4 : var0.staff()) {
            if (var4.region() == var2) {
               var1.computeIfAbsent(DonutRegions.NAMES[var2], k -> newKnownRegionRow(var4, k)).staff().add(var4);
            }
         }
      }

      for (StaffEntry var6 : var0.staff()) {
         if (var6.region() < 0) {
            var1.computeIfAbsent(var6.regionName(), StaffPanelRenderer::newUnknownRegionRow).staff().add(var6);
         }
      }

      return var1;
   }

   private static int regionColor(String var0) {
      for (int var1 = 0; var1 < ((String[])DonutRegions.NAMES).length; var1++) {
         if (DonutRegions.NAMES[var1].equalsIgnoreCase(var0)) {
            return WorldMap.textColor(var1);
         }
      }

      return -5196612;
   }

   static String formatAgeAgo(int var0) {
      if (var0 < 60) {
         int var1 = Math.max(0, var0);
         return var1 + "s ago";
      } else if (var0 < 3600) {
         int var2 = var0 / 60;
         return var2 + "m ago";
      } else if (var0 < 86400) {
         int var3 = var0 / 3600;
         return var3 + "h ago";
      } else {
         int var4 = var0 / 86400;
         return var4 + "d ago";
      }
   }

   private static List<ColoredTextPart> buildChangeParts(StaffChange var0) {
      ArrayList<ColoredTextPart> var1 = new ArrayList<>();
      if (var0 == null) {
         var1.add(new ColoredTextPart("No staff changes yet", -6643542));
         return var1;
      } else {
         var1.add(new ColoredTextPart(var0.name(), -1));
         String var2 = var0.kind();
         switch (var2) {
            case "join":
               var1.add(new ColoredTextPart(" joined: ", -6643542));
               var1.add(new ColoredTextPart(var0.to(), regionColor(var0.to())));
               break;
            case "leave":
               var1.add(new ColoredTextPart(" left: ", -6643542));
               var1.add(new ColoredTextPart(var0.from(), regionColor(var0.from())));
               break;
            default:
               var1.add(new ColoredTextPart(" moved: ", -6643542));
               var1.add(new ColoredTextPart(var0.from(), regionColor(var0.from())));
               var1.add(new ColoredTextPart(" > ", -6643542));
               var1.add(new ColoredTextPart(var0.to(), regionColor(var0.to())));
         }

         String var4 = formatAgeAgo(var0.ageSec());
         var1.add(new ColoredTextPart(", " + var4, -6643542));
         return var1;
      }
   }

   private static float[] measureLayout(Canvas var0, StaffPanelModel var1, Map<String, StaffRegionRow> var2, List<ColoredTextPart> var3) {
      int var4 = var1.textPx();
      float var5 = var4 + 4.0F;
      float var6 = var5 + 3.0F;
      float var7 = 0.0F;

      for (StaffRegionRow var9 : var2.values()) {
         var7 = Math.max(var7, var0.textWidth(var4, var9.label()));
      }

      var7 += 10.0F;
      float var18 = var4 * 15.0F;
      float var19 = 0.0F;
      int var10 = 0;

      for (StaffRegionRow var12 : var2.values()) {
         float var13 = 0.0F;
         var10++;

         for (StaffEntry var15 : var12.staff()) {
            float var16 = var5 + 4.0F + var0.textWidth(var4, var15.name());
            if (var13 > 0.0F && var13 + var16 > var18) {
               var13 = 0.0F;
               var10++;
            }

            var13 += var16 + 12.0F;
            var19 = Math.max(var19, var13 - 12.0F);
         }
      }

      float var20 = var2.isEmpty() ? 0.0F : var7 + var19;
      float var21 = var10 * var6;
      float var22 = 0.0F;

      for (ColoredTextPart var25 : var3) {
         var22 += var0.textWidth(var4, var25.text());
      }

      float var24 = Math.max(Math.max(var20, 150.0F), var22 + 16.0F + var0.textWidth(var4, var1.status())) + 16.0F;
      float var26 = 8.0F + var21 + (var2.isEmpty() ? 0.0F : 6.0F) + (var4 + 4.0F) + 8.0F - 2.0F;
      return new float[]{var24, var26, var7, var18, var21};
   }

   public static float[] measureSize(Canvas var0, StaffPanelModel var1) {
      float[] var2 = measureLayout(var0, var1, groupByRegion(var1), buildChangeParts(var1.change()));
      return new float[]{var2[0], var2[1]};
   }

   public static void render(Canvas var0, StaffPanelModel var1, float var2, float var3) {
      Map<String, StaffRegionRow> var4 = groupByRegion(var1);
      List<ColoredTextPart> var5 = buildChangeParts(var1.change());
      float[] var6 = measureLayout(var0, var1, var4, var5);
      float var7 = var6[0];
      float var8 = var6[1];
      float var9 = var6[2];
      float var10 = var6[3];
      float var11 = var6[4];
      int var12 = var1.textPx();
      float var13 = var12 + 4.0F;
      float var14 = var13 + 3.0F;
      float var15 = 8.0F;
      var0.fill(var2, var3, var2 + var7, var3 + var8, -938471402, 8.0F);
      float var16 = var2 + var15;
      float var17 = var3 + var15;
      float var18 = (var14 - var12) / 2.0F - 1.0F;
      float var19 = var17;
      int var20 = 0;

      for (StaffRegionRow var22 : var4.values()) {
         int var23 = var1.myRegion() >= 0 && ((StaffEntry)var22.staff().get(0)).region() == var1.myRegion() ? 1 : 0;
         int var24 = var22.color() | 0xFF000000;
         boolean var25 = false;

         for (StaffEntry var27 : var22.staff()) {
            var25 |= var1.flash().contains(var27.name().toLowerCase(Locale.ROOT));
         }

         if (var20++ > 0) {
            var0.fill(var2 + var15, Math.round(var17) - 1.0F, var2 + var7 - var15, Math.round(var17), 956301311, 0.0F);
         }

         int var44 = 0;
         float var28 = 0.0F;

         for (StaffEntry var30 : var22.staff()) {
            float var31 = var13 + 4.0F + var0.textWidth(var12, var30.name());
            if (var28 > 0.0F && var28 + var31 > var10) {
               var28 = 0.0F;
               var44++;
            }

            var28 += var31 + 12.0F;
         }

         if (var25) {
            var0.fill(var2 + 2.0F, var17, var2 + var7 - 2.0F, var17 + (var44 + 1) * var14 - 1.0F, withAlpha(var24, 0.1F + 0.22F * var1.pulse()), 4.0F);
         }

         var0.text(var12, var16, var17 + var18, var23 != 0 ? -45730 : var24, var22.label());
         float var45 = 0.0F;

         for (StaffEntry var47 : var22.staff()) {
            float var32 = var0.textWidth(var12, var47.name());
            float var33 = var13 + 4.0F + var32;
            if (var45 > 0.0F && var45 + var33 > var10) {
               var45 = 0.0F;
               var17 += var14;
            }

            float var34 = var16 + var9 + var45;
            float var35 = var17 + (var14 - var13) / 2.0F;
            boolean var36 = var1.flash().contains(var47.name().toLowerCase(Locale.ROOT));
            if (var36) {
               var0.fill(var34 - 3.0F, var17, var34 + var33 + 3.0F, var17 + var14 - 1.0F, withAlpha(var24, 0.3F + 0.5F * var1.pulse()), 3.0F);
            }

            var0.fill(var34 - 1.5F, var35 - 1.5F, var34 + var13 + 1.5F, var35 + var13 + 1.5F, var23 != 0 && !var47.old() ? -45730 : -939524096, 2.0F);
            var0.head(var47.name(), var34, var35, var13, var47.old() ? 0.4F : 1.0F);
            var0.text(var12, var34 + var13 + 4.0F, var17 + var18, var47.old() ? -7696487 : (var36 ? -1 : var24), var47.name());
            var45 += var33 + 12.0F;
         }

         var17 += var14;
      }

      if (!var4.isEmpty()) {
         var0.fill(Math.round(var16 + var9 - 6.0F), var19 + 1.0F, Math.round(var16 + var9 - 6.0F) + 1.0F, var17 - 2.0F, 956301311, 0.0F);
      }

      float var37 = var3 + var15 + var11 + (var4.isEmpty() ? 0.0F : 6.0F);
      var0.text(var12, var2 + var7 - var15 - var0.textWidth(var12, var1.status()), var37, var1.statusBad() ? -34212 : -6643542, var1.status());
      float var38 = var2 + var15;
      if (!var4.isEmpty()) {
         var0.fill(var2 + var15, Math.round(var37) - 4.0F, var2 + var7 - var15, Math.round(var37) - 3.0F, 956301311, 0.0F);
      }

      if (var1.change() != null && var1.flash().contains(var1.change().name().toLowerCase(Locale.ROOT))) {
         float var39 = 0.0F;

         for (ColoredTextPart var43 : var5) {
            var39 += var0.textWidth(var12, var43.text());
         }

         var0.fill(var38 - 3.0F, var37 - 1.0F, var38 + var39 + 3.0F, var37 + var12 + 3.0F, withAlpha(-1, 0.08F + 0.18F * var1.pulse()), 3.0F);
      }

      for (ColoredTextPart var42 : var5) {
         var0.text(var12, var38, var37, var42.argb(), var42.text());
         var38 += var0.textWidth(var12, var42.text());
      }
   }

   private static StaffRegionRow newUnknownRegionRow(String var0) {
      return new StaffRegionRow(var0, -5196612, new ArrayList());
   }

   private static StaffRegionRow newKnownRegionRow(StaffEntry var0, String var1) {
      return new StaffRegionRow(var1, WorldMap.textColor(var0.region()), new ArrayList<>());
   }
}
