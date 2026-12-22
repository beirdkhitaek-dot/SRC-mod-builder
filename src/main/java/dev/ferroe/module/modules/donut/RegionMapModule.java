package dev.ferroe.module.modules.donut;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.settings.SliderSetting;
import java.util.HashMap;
import java.util.Map;

public class RegionMapModule extends Module {
   public static final int MAP_SIZE = 9;
   private static final String[] TYPE_NAMES = new String[]{"EU Central", "EU West", "NA East", "NA West", "Asia", "Oceania"};
   private static final int[] TYPE_COLORS = new int[]{rgb(159, 206, 99), rgb(0, 166, 99), rgb(79, 173, 234), rgb(47, 110, 186), rgb(245, 194, 66), rgb(252, 136, 3)};
   /** Advanced (baltop/media) category labels + RGB fills. Index 0 = none. */
   private static final String[] ADV_NAMES = new String[]{
         "",
         "Glitched (no rtp spots)",
         "Good for media / baltop",
         "Good for media / other bases"
   };
   private static final int[] ADV_COLORS = new int[]{
         0,
         rgb(190, 60, 220),
         rgb(70, 130, 220),
         rgb(170, 170, 170)
   };
   private static final int ADV_GLITCHED = 1;
   private static final int ADV_MEDIA_BALTOP = 2;
   private static final int ADV_MEDIA_OTHER = 3;
   private static final int[][] LAYOUT = new int[][]{
         {82, 5}, {100, 3}, {101, 3}, {102, 3}, {103, 2}, {104, 2}, {105, 2}, {106, 2}, {91, 2},
         {83, 5}, {44, 3}, {75, 3}, {42, 3}, {41, 2}, {40, 2}, {39, 2}, {38, 2}, {92, 2},
         {84, 5}, {45, 3}, {14, 3}, {13, 3}, {12, 2}, {11, 2}, {10, 2}, {37, 2}, {93, 2},
         {85, 5}, {46, 5}, {74, 5}, {3, 3}, {2, 2}, {1, 2}, {25, 2}, {36, 2}, {94, 2},
         {86, 4}, {47, 4}, {72, 4}, {71, 4}, {5, 2}, {4, 2}, {24, 2}, {35, 2}, {95, 2},
         {87, 4}, {51, 1}, {17, 1}, {9, 0}, {8, 0}, {7, 0}, {23, 0}, {34, 0}, {96, 2},
         {88, 4}, {54, 1}, {18, 1}, {61, 0}, {62, 0}, {21, 0}, {22, 0}, {33, 0}, {97, 0},
         {89, 0}, {26, 1}, {27, 0}, {28, 0}, {29, 0}, {30, 0}, {59, 0}, {32, 0}, {98, 0},
         {90, 0}, {107, 1}, {108, 1}, {109, 1}, {110, 1}, {111, 1}, {112, 1}, {113, 1}, {99, 0}
   };
   private static final Map<Integer, Integer> CATEGORY_BY_REGION = new HashMap<>();
   private static final int[] REGION_ID = new int[81];
   private static final int[] REGION_TYPE = new int[81];
   private static final int[] REGION_CATEGORY = new int[81];

   public final ModeSetting mode = this.addSetting(new ModeSetting(
         "Mode",
         "Default continent colours, or advanced baltop/media highlights.",
         "Default",
         "Default", "Advanced"));
   public final SliderSetting opacity = (SliderSetting) this.addSetting(new SliderSetting("Opacity", "Region cell fill opacity.", 90.0, 10.0, 100.0, 5.0, "%"));
   public final BooleanSetting gridLines = (BooleanSetting) this.addSetting(new BooleanSetting("Grid Lines", "Draw the accent lines between region cells.", true));
   public final BooleanSetting cellNumbers = (BooleanSetting) this.addSetting(new BooleanSetting("Cell Numbers", "Show each region's ID number in its cell.", true));
   public final BooleanSetting legend = (BooleanSetting) this.addSetting(new BooleanSetting("Legend", "Show the colour legend below the grid.", true));

   public RegionMapModule() {
      super("Region Map", "DonutSMP server region map on the HUD.", Category.DONUT);
   }

   private static int rgb(int r, int g, int b) {
      return r << 16 | g << 8 | b;
   }

   public boolean isAdvanced() {
      return this.mode.is("Advanced");
   }

   public int mapSize() {
      return 9;
   }

   public int regionTypeCount() {
      return TYPE_NAMES.length;
   }

   public int advancedCategoryCount() {
      return ADV_NAMES.length - 1;
   }

   public String regionTypeName(int type) {
      return type >= 0 && type < TYPE_NAMES.length ? TYPE_NAMES[type] : "";
   }

   public int regionTypeRgb(int type) {
      return type >= 0 && type < TYPE_COLORS.length ? TYPE_COLORS[type] : 16777215;
   }

   public String advancedCategoryName(int category) {
      return category > 0 && category < ADV_NAMES.length ? ADV_NAMES[category] : "";
   }

   public int advancedCategoryRgb(int category) {
      return category > 0 && category < ADV_COLORS.length ? ADV_COLORS[category] : 16777215;
   }

   public int regionTypeAt(int index) {
      return index >= 0 && index < REGION_TYPE.length ? REGION_TYPE[index] : -1;
   }

   public int regionCategoryAt(int index) {
      return index >= 0 && index < REGION_CATEGORY.length ? REGION_CATEGORY[index] : 0;
   }

   public int regionIdAt(int index) {
      return index >= 0 && index < REGION_ID.length ? REGION_ID[index] : -1;
   }

   /** Cell fill RGB for current mode, or -1 when the cell should stay empty (advanced). */
   public int cellFillRgb(int index) {
      if (this.isAdvanced()) {
         int cat = this.regionCategoryAt(index);
         return cat > 0 ? this.advancedCategoryRgb(cat) : -1;
      }
      int type = this.regionTypeAt(index);
      return type >= 0 ? this.regionTypeRgb(type) : -1;
   }

   public int[] worldToGrid(double worldX, double worldZ) {
      int gx = (int) Math.floor((worldX + 225000.0) / 50000.0);
      int gz = (int) Math.floor((worldZ + 225000.0) / 50000.0);
      return new int[]{gx, gz};
   }

   public double[] worldToCellPosition(double worldX, double worldZ) {
      double cx = (worldX + 225000.0) % 50000.0 / 50000.0;
      double cz = (worldZ + 225000.0) % 50000.0 / 50000.0;
      if (cx < 0.0) {
         ++cx;
      }
      if (cz < 0.0) {
         ++cz;
      }
      return new double[]{Math.clamp(cx, 0.0, 1.0), Math.clamp(cz, 0.0, 1.0)};
   }

   public int regionIdAtWorld(double worldX, double worldZ) {
      int[] g = this.worldToGrid(worldX, worldZ);
      return g[0] >= 0 && g[0] < 9 && g[1] >= 0 && g[1] < 9 ? this.regionIdAt(g[1] * 9 + g[0]) : -1;
   }

   public int regionTypeAtWorld(double worldX, double worldZ) {
      int[] g = this.worldToGrid(worldX, worldZ);
      return g[0] >= 0 && g[0] < 9 && g[1] >= 0 && g[1] < 9 ? this.regionTypeAt(g[1] * 9 + g[0]) : -1;
   }

   public int regionCategoryAtWorld(double worldX, double worldZ) {
      int[] g = this.worldToGrid(worldX, worldZ);
      return g[0] >= 0 && g[0] < 9 && g[1] >= 0 && g[1] < 9 ? this.regionCategoryAt(g[1] * 9 + g[0]) : 0;
   }

   public int currentRegionId() {
      net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
      return player == null ? -1 : this.regionIdAtWorld(player.getX(), player.getZ());
   }

   static {
      CATEGORY_BY_REGION.put(89, ADV_GLITCHED);
      CATEGORY_BY_REGION.put(90, ADV_GLITCHED);
      CATEGORY_BY_REGION.put(97, ADV_GLITCHED);
      CATEGORY_BY_REGION.put(101, ADV_GLITCHED);
      CATEGORY_BY_REGION.put(103, ADV_GLITCHED);
      CATEGORY_BY_REGION.put(104, ADV_GLITCHED);

      CATEGORY_BY_REGION.put(4, ADV_MEDIA_BALTOP);
      CATEGORY_BY_REGION.put(5, ADV_MEDIA_BALTOP);
      CATEGORY_BY_REGION.put(8, ADV_MEDIA_BALTOP);
      CATEGORY_BY_REGION.put(30, ADV_MEDIA_BALTOP);

      CATEGORY_BY_REGION.put(2, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(7, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(28, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(29, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(32, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(34, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(59, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(86, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(88, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(98, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(99, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(109, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(112, ADV_MEDIA_OTHER);
      CATEGORY_BY_REGION.put(113, ADV_MEDIA_OTHER);

      for (int i = 0; i < LAYOUT.length && i < REGION_ID.length; ++i) {
         if (LAYOUT[i].length >= 2) {
            int id = LAYOUT[i][0];
            REGION_ID[i] = id;
            REGION_TYPE[i] = Math.min(LAYOUT[i][1], TYPE_NAMES.length - 1);
            REGION_CATEGORY[i] = CATEGORY_BY_REGION.getOrDefault(id, 0);
         } else {
            REGION_TYPE[i] = -1;
            REGION_CATEGORY[i] = 0;
         }
      }
   }
}
