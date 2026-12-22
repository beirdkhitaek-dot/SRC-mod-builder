package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.module.Module;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.anim.Easing;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Lists modules that have a keybind — module name on the left, key on the right.
 */
public class KeybindsHud extends HudComponent {
   private static final float PAD = 8.0F;
   private static final float HEADER_H = 16.0F;
   private static final float ROW_H = 19.0F;
   private static final float ROW_GAP = 3.0F;
   private static final float ICON = 11.0F;
   private static final float FONT_HEADER = 9.0F;
   private static final float FONT_MODULE = 11.0F;
   private static final float FONT_KEY = 10.0F;
   private static final float ROW_PAD = 8.0F;
   private static final float NAME_KEY_GAP = 12.0F;
   private static final float MIN_W = 108.0F;

   private final ModuleManager modules;
   private final ThemeManager themes;
   private final Map<Module, Animation> rowAnim = new HashMap<>();

   public KeybindsHud(ModuleManager modules, ThemeManager themes, BooleanSupplier visible) {
      super("keybinds", 0.012F, 0.38F, visible);
      this.modules = modules;
      this.themes = themes;
   }

   private boolean showInKeybinds(Module module) {
      if (module == modules.clickGui || !module.getKeybind().isBound()) {
         return false;
      }
      // Hold-zoom is transient — only list toggle-bound modules.
      if (module == modules.zoom && modules.zoom.isHoldMode()) {
         return false;
      }
      return true;
   }

   private List<Module> boundModules() {
      List<Module> out = new ArrayList<>();
      for (Module module : modules.all()) {
         if (showInKeybinds(module)) {
            out.add(module);
         }
      }
      out.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
      return out;
   }

   private float rowContentWidth(NVGRenderer vg, Module module) {
      String name = module.getName().toUpperCase();
      String key = module.getKeybind().keyName().toUpperCase();
      return ROW_PAD + vg.textWidth(name, FONT_MODULE) + NAME_KEY_GAP + vg.textWidth(key, FONT_KEY) + ROW_PAD;
   }

   @Override
   public float measureWidth(NVGRenderer vg) {
      float w = MIN_W;
      w = Math.max(w, PAD + ICON + 6.0F + vg.textWidth("KEYBINDS", FONT_HEADER) + PAD);
      for (Module module : boundModules()) {
         w = Math.max(w, PAD * 2.0F + rowContentWidth(vg, module));
      }
      return w;
   }

   @Override
   public float measureHeight(NVGRenderer vg) {
      List<Module> rows = boundModules();
      if (rows.isEmpty()) {
         return PAD + HEADER_H + PAD + 18.0F + PAD;
      }
      float listH = 0.0F;
      for (Module module : rows) {
         Animation anim = rowAnim.computeIfAbsent(module, m -> new Animation(200.0F, 1.0F, Easing.EASE_OUT_CUBIC));
         listH += (ROW_H + ROW_GAP) * anim.value();
      }
      return PAD + HEADER_H + 6.0F + listH - ROW_GAP + PAD;
   }

   @Override
   public void render(NVGRenderer vg, float x, float y, float w, float h) {
      Theme theme = themes.current();
      List<Module> rows = boundModules();

      HudWash.listPanel(vg, x, y, w, h);

      float headerY = y + PAD + HEADER_H * 0.5F;
      drawKeyIcon(vg, x + PAD, headerY - ICON * 0.5F, ICON, theme.accentBright());
      vg.text("KEYBINDS", x + PAD + ICON + 6.0F, headerY, FONT_HEADER, theme.textPrimary());

      float rowY = y + PAD + HEADER_H + 6.0F;
      if (rows.isEmpty()) {
         vg.text("No binds set", x + PAD, rowY + 9.0F, FONT_MODULE, theme.textMuted());
         return;
      }

      for (Module module : rows) {
         Animation anim = rowAnim.computeIfAbsent(module, m -> new Animation(200.0F, 1.0F, Easing.EASE_OUT_CUBIC));
         anim.setTarget(1.0F);
         float t = anim.value();
         if (t <= 0.01F) {
            continue;
         }
         drawRow(vg, theme, module, x + PAD, rowY, w - PAD * 2.0F, t);
         rowY += (ROW_H + ROW_GAP) * t;
      }

      // Fade out rows that lost their bind or are hidden from this HUD.
      rowAnim.entrySet().removeIf(e -> {
         if (showInKeybinds(e.getKey())) {
            return false;
         }
         e.getValue().setTarget(0.0F);
         return e.getValue().value() <= 0.01F;
      });
   }

   private void drawRow(NVGRenderer vg, Theme theme, Module module, float x, float y, float w, float t) {
      String name = module.getName().toUpperCase();
      String key = module.getKeybind().keyName().toUpperCase();
      boolean on = module.isEnabled();

      vg.save();
      vg.alpha(t);
      vg.translate((1.0F - t) * -8.0F, 0.0F);

      int fill = Colors.withAlpha(Colors.rgb(12, 12, 28), on ? 0.55F : 0.38F);
      vg.rect(x, y, w, ROW_H, HudWash.ROW_RADIUS, fill);

      float cy = y + ROW_H * 0.5F;
      int nameColor = on ? theme.textPrimary() : theme.textMuted();
      float nameX = x + ROW_PAD;
      float nameW = vg.textWidth(name, FONT_MODULE);
      float keyW = vg.textWidth(key, FONT_KEY);
      float keyX = x + w - ROW_PAD - keyW;
      vg.text(name, nameX, cy, FONT_MODULE, nameColor);
      if (on) {
         vg.textGradient(key, keyX, cy, FONT_KEY, theme.accentBright(), theme.accent());
      } else {
         vg.text(key, keyX, cy, FONT_KEY, theme.textDisabled());
      }

      vg.restore();
   }

   /** Outline keyboard glyph — six keys inset so they never clip the border. */
   private static void drawKeyIcon(NVGRenderer vg, float x, float y, float size, int color) {
      float bodyW = size;
      float bodyH = size * 0.72F;
      float stroke = Math.max(1.0F, size * 0.09F);
      int outline = Colors.withAlpha(color, 0.88F);
      int keyCol = Colors.withAlpha(color, 0.92F);
      vg.rectOutline(x, y, bodyW, bodyH, size * 0.14F, stroke, outline);

      // Inner content box = outline inset by stroke + a small gap.
      float inset = stroke + size * 0.10F;
      float innerX = x + inset;
      float innerY = y + inset;
      float innerW = bodyW - inset * 2.0F;
      float innerH = bodyH - inset * 2.0F;
      int cols = 3;
      int rows = 2;
      float gapX = innerW * 0.10F;
      float gapY = innerH * 0.16F;
      float keyW = (innerW - gapX * (cols - 1)) / cols;
      float keyH = (innerH - gapY * (rows - 1)) / rows;
      for (int row = 0; row < rows; ++row) {
         for (int col = 0; col < cols; ++col) {
            float kx = innerX + col * (keyW + gapX);
            float ky = innerY + row * (keyH + gapY);
            vg.rect(kx, ky, keyW, keyH, Math.max(0.4F, size * 0.05F), keyCol);
         }
      }
   }
}
