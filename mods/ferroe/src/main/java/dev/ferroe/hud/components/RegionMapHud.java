package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.module.modules.donut.RegionMapModule;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import net.minecraft.client.player.LocalPlayer;

/**
 * Donut region grid. Layout: inset header band, recessed grid well, left-aligned legend.
 * Default mode uses continent colours; Advanced highlights glitched / media regions.
 */
public class RegionMapHud extends HudComponent {
   private static final float PAD = 7.0F;
   private static final float HEADER_H = 16.0F;
   private static final float HEADER_GAP = 4.0F;
   private static final float CELL = 12.0F;
   private static final float CELL_INNER = 10.0F;
   private static final float CELL_INSET = 1.0F;
   private static final float CELL_RADIUS = 1.5F;
   private static final float SWATCH = 4.0F;
   private static final float SWATCH_GAP = 3.0F;
   private static final float GRID = 108.0F;
   private static final float GAP_LEGEND = 7.0F;
   private static final float LEGEND_ROW = 12.0F;
   private static final int LEGEND_COLS_DEFAULT = 2;
   private static final float LEGEND_FONT = 6.5F;
   private static final float LEGEND_TEXT_MAX_DEFAULT = 54.0F;
   private static final float LEGEND_TEXT_MAX_ADVANCED = 96.0F;
   private static final float PANEL_RADIUS = HudWash.BIG_RADIUS;

   private final RegionMapModule module;
   private final ThemeManager themes;

   public RegionMapHud(RegionMapModule module, ThemeManager themes) {
      super("regionMap", 0.008F, 0.05F, module::isEnabled);
      this.module = module;
      this.themes = themes;
   }

   private boolean advanced() {
      return this.module.isAdvanced();
   }

   private float legendRows() {
      if (this.advanced()) {
         return (float) this.module.advancedCategoryCount();
      }
      return (float) Math.ceil((double) this.module.regionTypeCount() / (double) LEGEND_COLS_DEFAULT);
   }

   @Override
   public float measureWidth(NVGRenderer vg) {
      return PAD + GRID + PAD;
   }

   @Override
   public float measureHeight(NVGRenderer vg) {
      float h = PAD + HEADER_H + HEADER_GAP + GRID + PAD;
      if (this.module.legend.get()) {
         h += GAP_LEGEND + this.legendRows() * LEGEND_ROW;
      }
      return h;
   }

   @Override
   public void render(NVGRenderer vg, float x, float y, float w, float h) {
      Theme theme = this.themes.current();
      LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
      if (player == null) {
         return;
      }

      HudWash.panel(vg, x, y, w, h, PANEL_RADIUS);

      float gridX = x + PAD;
      float headerY = y + PAD;
      this.drawHeader(vg, theme, x, headerY, w);
      float gridY = headerY + HEADER_H + HEADER_GAP;
      this.drawGrid(vg, theme, player, gridX, gridY);
      if (this.module.legend.get()) {
         if (this.advanced()) {
            int currentCat = this.module.regionCategoryAtWorld(player.getX(), player.getZ());
            this.drawAdvancedLegend(vg, theme, gridX, gridY + GRID + GAP_LEGEND, currentCat);
         } else {
            int currentType = this.module.regionTypeAtWorld(player.getX(), player.getZ());
            this.drawDefaultLegend(vg, theme, gridX, gridY + GRID + GAP_LEGEND, currentType);
         }
      }
   }

   private void drawHeader(NVGRenderer vg, Theme theme, float x, float y, float w) {
      float bandY = y;
      vg.rect(x + PAD, bandY, w - PAD * 2.0F, HEADER_H, 3.5F, Colors.withAlpha(Colors.rgb(12, 12, 28), 0.42F));
      String label = this.advanced() ? "Region Map · Adv" : "Region Map";
      float tw = vg.textWidth(label, 8.5F);
      float cy = bandY + HEADER_H / 2.0F;
      vg.text(label, x + (w - tw) / 2.0F, cy, 8.5F, theme.textPrimary());
   }

   private void drawGrid(NVGRenderer vg, Theme theme, LocalPlayer player, float gridX, float gridY) {
      int n = this.module.mapSize();
      int alpha = (int) (Math.clamp(this.module.opacity.getFloat() / 100.0F, 0.0F, 1.0F) * 255.0F);
      vg.rect(gridX - 1.0F, gridY - 1.0F, GRID + 2.0F, GRID + 2.0F, 4.0F, Colors.withAlpha(Colors.rgb(6, 6, 14), 0.38F));
      vg.save();
      vg.scissor(gridX, gridY, GRID, GRID);

      for (int row = 0; row < n; ++row) {
         for (int col = 0; col < n; ++col) {
            int index = row * n + col;
            int fillRgb = this.module.cellFillRgb(index);
            if (fillRgb >= 0) {
               int argb = Colors.withAlpha(0xFF000000 | fillRgb, alpha);
               float cx = gridX + (float) col * CELL + CELL_INSET;
               float cyc = gridY + (float) row * CELL + CELL_INSET;
               vg.rect(cx, cyc, CELL_INNER, CELL_INNER, CELL_RADIUS, argb);
            }
         }
      }

      if (this.module.gridLines.get()) {
         int line = Colors.withAlpha(theme.divider(), 0.65F);
         for (int i = 0; i <= n; ++i) {
            float p = (float) i * CELL;
            vg.line(gridX + p, gridY, gridX + p, gridY + GRID, 0.75F, line);
            vg.line(gridX, gridY + p, gridX + GRID, gridY + p, 0.75F, line);
         }
      }

      int[] g = this.module.worldToGrid(player.getX(), player.getZ());
      boolean onMap = g[0] >= 0 && g[0] < n && g[1] >= 0 && g[1] < n;
      if (onMap) {
         float cx = gridX + (float) g[0] * CELL;
         float cyc = gridY + (float) g[1] * CELL;
         vg.rectOutline(cx + 0.5F, cyc + 0.5F, 11.0F, 11.0F, 2.0F, 1.5F, theme.accentBright());
      }

      if (this.module.cellNumbers.get()) {
         for (int row = 0; row < n; ++row) {
            for (int col = 0; col < n; ++col) {
               int index = row * n + col;
               if (this.module.regionTypeAt(index) < 0) {
                  continue;
               }
               String num = String.valueOf(this.module.regionIdAt(index));
               float fs = num.length() >= 3 ? 5.5F : 6.5F;
               float tw = vg.textWidth(num, fs);
               float tx = gridX + (float) col * CELL + (CELL - tw) / 2.0F;
               float ty = gridY + (float) row * CELL + 6.0F;
               vg.text(num, tx + 0.5F, ty + 0.5F, fs, Colors.withAlpha(-16777216, 0.5F));
               vg.text(num, tx, ty, fs, Colors.withAlpha(theme.textPrimary(), 0.94F));
            }
         }
      }

      vg.restore();
   }

   private void drawDefaultLegend(NVGRenderer vg, Theme theme, float lx, float ly, int currentType) {
      float colW = GRID / (float) LEGEND_COLS_DEFAULT;

      for (int type = 0; type < this.module.regionTypeCount(); ++type) {
         int col = type % LEGEND_COLS_DEFAULT;
         int row = type / LEGEND_COLS_DEFAULT;
         float ex = lx + (float) col * colW;
         float ey = ly + (float) row * LEGEND_ROW + 6.0F;
         vg.rect(ex, ey - SWATCH / 2.0F, SWATCH, SWATCH, 1.0F, 0xFF000000 | this.module.regionTypeRgb(type));
         boolean here = type == currentType;
         String name = this.module.regionTypeName(type);
         vg.textTruncated(name, ex + SWATCH + SWATCH_GAP, ey, LEGEND_FONT,
               here ? theme.accentBright() : theme.textMuted(), LEGEND_TEXT_MAX_DEFAULT);
      }
   }

   private void drawAdvancedLegend(NVGRenderer vg, Theme theme, float lx, float ly, int currentCat) {
      int count = this.module.advancedCategoryCount();
      for (int i = 0; i < count; ++i) {
         int category = i + 1;
         float ey = ly + (float) i * LEGEND_ROW + 6.0F;
         vg.rect(lx, ey - SWATCH / 2.0F, SWATCH, SWATCH, 1.0F, 0xFF000000 | this.module.advancedCategoryRgb(category));
         boolean here = category == currentCat;
         String name = this.module.advancedCategoryName(category);
         vg.textTruncated(name, lx + SWATCH + SWATCH_GAP, ey, LEGEND_FONT,
               here ? theme.accentBright() : theme.textMuted(), LEGEND_TEXT_MAX_ADVANCED);
      }
   }
}
