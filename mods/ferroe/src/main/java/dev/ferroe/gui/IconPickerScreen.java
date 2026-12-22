package dev.ferroe.gui;

import dev.ferroe.FerroeClient;
import dev.ferroe.gui.picker.PickerGrid;
import dev.ferroe.gui.util.TextEditSupport;
import dev.ferroe.gui.util.UiTabs;
import dev.ferroe.gui.widget.ColorWidget;
import dev.ferroe.render.NvgDrawable;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.util.UiCoords;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class IconPickerScreen extends Screen implements NvgDrawable {
   private static final float HEADER_H = 68.0F;
   private static final float SEARCH_H = 30.0F;
   private static final float TAB_H = 28.0F;
   private static final float PAD = 12.0F;
   private static final int COLS = 10;
   private static final float CELL = 50.0F;
   private static final float ICON = 40.0F;
   private static final float PANEL_RADIUS = 8.0F;

   private enum ViewTab { ALL, SELECTED }

   private final Screen parent;
   private final PickerGrid model;
   private final ThemeManager themes;
   private final StringBuilder search = new StringBuilder();
   private boolean searchFocused;
   private final boolean[] searchSelectAll = {false};
   private ViewTab viewTab = ViewTab.ALL;
   private List<PickerGrid.Cell> filtered = List.of();
   private String lastQuery = null;
   private ViewTab lastTab;
   private boolean filterDirty = true;
   private float scroll;
   private float maxScroll;
   private ColorSetting colorSetting;
   private String colorTitle;
   private ColorWidget colorWidget;
   private final float[] popupRect = new float[4];
   private final float[] closeRect = new float[4];
   private final float[] searchRect = new float[4];
   private final float[] tabAllRect = new float[4];
   private final float[] tabSelRect = new float[4];

   public IconPickerScreen(Screen parent, PickerGrid model, ThemeManager themes) {
      super(Component.literal(model.title()));
      this.parent = parent;
      this.model = model;
      this.themes = themes;
   }

   private void refreshFilter() {
      String q = this.search.toString().trim().toLowerCase(Locale.ROOT);
      if (this.filterDirty || !q.equals(this.lastQuery) || this.viewTab != this.lastTab) {
         this.lastQuery = q;
         this.lastTab = this.viewTab;
         this.filterDirty = false;
         List<PickerGrid.Cell> out = new ArrayList<>();
         for (PickerGrid.Cell cell : this.model.cells()) {
            if ((this.viewTab != ViewTab.SELECTED || cell.enabled()) && (q.isEmpty() || cell.matches(q))) {
               out.add(cell);
            }
         }
         this.filtered = out;
         this.scroll = 0.0F;
      }
   }

   private Layout layout() {
      float uiW = OverlayRenderer.uiWidth();
      float uiH = OverlayRenderer.uiHeight();
      float gridW = COLS * CELL;
      float panelW = Math.min(uiW - 24.0F, gridW + PAD * 2.0F);
      float headerBlock = HEADER_H + SEARCH_H;
      float visibleRows = Math.min(7.2F, Math.max(4.0F, (uiH * 0.55F - headerBlock) / CELL));
      float panelH = Math.min(uiH * 0.72F, headerBlock + visibleRows * CELL + PAD);
      float px = (uiW - panelW) / 2.0F;
      float py = (uiH - panelH) / 2.0F;
      float gridX = px + (panelW - gridW) / 2.0F;
      float gridY = py + headerBlock;
      float gridH = panelH - headerBlock - PAD;
      return new Layout(px, py, panelW, panelH, gridX, gridY, gridW, gridH, COLS, CELL, ICON);
   }

   private float contentHeight(Layout l) {
      int rows = (this.filtered.size() + l.cols() - 1) / l.cols();
      return (float) rows * l.cell();
   }

   @Override
   public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
      UiCoords.updateFromGui(mouseX, mouseY);
      this.refreshFilter();
      Layout l = this.layout();
      this.maxScroll = Math.max(0.0F, this.contentHeight(l) - l.gridH());
      this.scroll = Math.clamp(this.scroll, 0.0F, this.maxScroll);
      float uiScale = OverlayRenderer.uiScale();
      double guiScale = this.minecraft.getWindow().getGuiScale();
      float k = (float) ((double) uiScale / guiScale);

      // Soft dim — same family as ClickGUI, not a solid purple wash.
      Theme theme = this.themes.current();
      gg.fill(0, 0, this.width, this.height, Colors.withAlpha(0x06060E, 0.45F));
      fillRoundedRectV(gg, l.px() * k, l.py() * k, l.panelW() * k, l.panelH() * k, PANEL_RADIUS * k,
         theme.background(), theme.backgroundTo());

      gg.enableScissor(gi(l.gridX() * k), gi(l.gridY() * k), gi((l.gridX() + l.gridW()) * k), gi((l.gridY() + l.gridH()) * k));
      int first = Math.max(0, (int) (this.scroll / l.cell()) * l.cols());
      int perView = l.cols() * ((int) (l.gridH() / l.cell()) + 3);
      int last = Math.min(this.filtered.size(), first + perView);
      Matrix3x2fStack pose = gg.pose();

      for (int i = first; i < last; ++i) {
         PickerGrid.Cell cell = this.filtered.get(i);
         int col = i % l.cols();
         int row = i / l.cols();
         float cx = l.gridX() + (float) col * l.cell() + (l.cell() - l.icon()) / 2.0F;
         float cy = l.gridY() - this.scroll + (float) row * l.cell() + (l.cell() - l.icon()) / 2.0F;
         float sc = l.icon() * k / 16.0F;
         pose.pushMatrix();
         pose.translate(cx * k, cy * k);
         pose.scale(sc, sc);
         gg.renderItem(cell.icon(), 0, 0);
         pose.popMatrix();
      }
      gg.disableScissor();
      OverlayRenderer.renderScreenFallback(gg, this, mouseX, mouseY);
   }

   private static int gi(float v) {
      return Math.round(v);
   }

   private static void fillRoundedRectV(GuiGraphics gg, float x, float y, float w, float h, float radius, int top, int bottom) {
      int x0 = Math.round(x);
      int y0 = Math.round(y);
      int x1 = Math.round(x + w);
      int y1 = Math.round(y + h);
      int height = y1 - y0;
      int width = x1 - x0;
      if (height <= 0 || width <= 0) {
         return;
      }
      int r = Math.min(Math.round(radius), Math.min(width, height) / 2);
      for (int row = 0; row < height; ++row) {
         int inset = 0;
         if (r > 0) {
            int dy = row < r ? row : (row >= height - r ? height - 1 - row : -1);
            if (dy >= 0) {
               double off = (double) (r - dy) - 0.5;
               inset = (int) Math.round((double) r - Math.sqrt(Math.max(0.0, (double) r * (double) r - off * off)));
            }
         }
         int color = Colors.lerp(top, bottom, height <= 1 ? 0.0F : (float) row / (float) (height - 1));
         gg.fill(x0 + inset, y0 + row, x1 - inset, y0 + row + 1, color);
      }
   }

   @Override
   public void renderNvg(NVGRenderer vg, float mouseX, float mouseY, float uiWidth, float uiHeight) {
      if (!vg.hasFont()) {
         return;
      }
      Theme theme = this.themes.current();
      Layout l = this.layout();
      boolean blink = System.nanoTime() / 400000000L % 2L == 0L;
      vg.rectOutline(l.px(), l.py(), l.panelW(), l.panelH(), PANEL_RADIUS, 1.1F, Colors.withAlpha(theme.accent(), 0.32F));
      vg.text(this.model.title().toUpperCase(Locale.ROOT), l.px() + 12.0F, l.py() + 16.0F, 14.0F, theme.accentBright());
      vg.rect(l.px() + 1.0F, l.py() + 48.0F, l.panelW() - 2.0F, 1.0F, 0.0F, Colors.withAlpha(theme.accent(), 0.16F));

      float tabY = l.py() + 28.0F;
      float tabPad = 12.0F;
      float tabGap = 6.0F;
      float tabFont = 14.0F;
      String[] labels = {"All Blocks", "Selected"};
      ViewTab[] tabs = {ViewTab.ALL, ViewTab.SELECTED};
      float tx = l.px() + 12.0F;
      for (int i = 0; i < labels.length; i++) {
         float tw = vg.textWidth(labels[i], tabFont) + tabPad * 2.0F;
         float[] rect = i == 0 ? this.tabAllRect : this.tabSelRect;
         boolean th = mouseX >= tx && mouseX <= tx + tw && mouseY >= tabY && mouseY <= tabY + TAB_H;
         UiTabs.Layout layout = UiTabs.draw(vg, theme, tx, tabY, labels[i], tabFont, tabPad, TAB_H, this.viewTab == tabs[i], th);
         rect[0] = layout.x();
         rect[1] = layout.y();
         rect[2] = layout.x() + layout.w();
         rect[3] = layout.y() + layout.h();
         tx = layout.x() + layout.w() + tabGap;
      }

      float closeCx = l.px() + l.panelW() - 15.0F;
      float closeCy = l.py() + 16.0F;
      boolean closeHover = Math.abs(mouseX - closeCx) < 10.0F && Math.abs(mouseY - closeCy) < 10.0F;
      if (closeHover) {
         vg.rect(closeCx - 9.0F, closeCy - 9.0F, 18.0F, 18.0F, 3.0F, Colors.withAlpha(theme.accent(), 0.14F));
      }
      vg.cross(closeCx - 5.5F, closeCy - 5.5F, 11.0F, 1.6F, closeHover ? theme.accentBright() : theme.textMuted());
      this.closeRect[0] = closeCx - 10.0F;
      this.closeRect[1] = closeCy - 10.0F;
      this.closeRect[2] = closeCx + 10.0F;
      this.closeRect[3] = closeCy + 10.0F;

      float sx = l.px() + 12.0F;
      float sy = l.py() + HEADER_H + 2.0F;
      float sh = 22.0F;
      float sw = l.panelW() - 24.0F;
      this.searchRect[0] = sx;
      this.searchRect[1] = sy;
      this.searchRect[2] = sx + sw;
      this.searchRect[3] = sy + sh;
      vg.rect(sx, sy, sw, sh, 4.0F, this.searchFocused ? Colors.withAlpha(theme.accent(), 0.12F) : Colors.withAlpha(-16777216, 0.42F));
      vg.rectOutline(sx, sy, sw, sh, 4.0F, 1.0F,
         Colors.withAlpha(this.searchFocused ? theme.accentBright() : theme.accent(), this.searchFocused ? 0.85F : 0.28F));
      float ix = sx + 12.0F;
      float iy = sy + sh / 2.0F;
      vg.circleOutline(ix, iy - 1.0F, 4.0F, 1.3F, theme.textMuted());
      vg.line(ix + 3.0F, iy + 2.0F, ix + 6.0F, iy + 5.0F, 1.3F, theme.textMuted());
      float textX = sx + 24.0F;
      if (this.search.length() == 0 && !this.searchFocused) {
         vg.text("Search…", textX, iy, 12.0F, theme.textDisabled());
      } else {
         float w = 0.0F;
         if (this.search.length() > 0) {
            w = vg.text(this.search.toString(), textX, iy, 12.0F, theme.textPrimary());
         }
         if (this.searchFocused && blink && !this.searchSelectAll[0]) {
            vg.rect(textX + w + 1.5F, iy - 6.0F, 1.4F, 12.0F, 0.7F, theme.accentBright());
         }
      }

      vg.save();
      vg.scissor(l.gridX(), l.gridY(), l.gridW(), l.gridH());
      int first = Math.max(0, (int) (this.scroll / l.cell()) * l.cols());
      int perView = l.cols() * ((int) (l.gridH() / l.cell()) + 3);
      int last = Math.min(this.filtered.size(), first + perView);
      int hovered = this.cellAt(mouseX, mouseY, l);

      for (int i = first; i < last; ++i) {
         PickerGrid.Cell cell = this.filtered.get(i);
         int col = i % l.cols();
         int row = i / l.cols();
         float cellX = l.gridX() + (float) col * l.cell();
         float cellY = l.gridY() - this.scroll + (float) row * l.cell();
         float pad = 3.0F;
         float bx = cellX + pad;
         float by = cellY + pad;
         float bs = l.cell() - pad * 2.0F;
         boolean active = cell.enabled();
         if (i == hovered) {
            vg.rect(bx, by, bs, bs, 3.0F, Colors.withAlpha(theme.accent(), active ? 0.07F : 0.12F));
         }
         if (active) {
            int c = cell.color() | 0xFF000000;
            vg.rectOutline(bx, by, bs, bs, 3.0F, 1.4F, Colors.withAlpha(c, 0.92F));
            float mark = 7.0F;
            float mx0 = bx + bs - mark - 2.0F;
            float my0 = by + 2.0F;
            vg.rect(mx0, my0, mark, mark, 1.5F, c);
            vg.rectOutline(mx0, my0, mark, mark, 1.5F, 0.8F, Colors.withAlpha(0xFF000000, 0.35F));
         }
      }
      vg.restore();

      if (this.filtered.isEmpty() && this.viewTab == ViewTab.SELECTED) {
         vg.text("No blocks selected", l.gridX() + 4.0F, l.gridY() + 16.0F, 12.0F, theme.textDisabled());
      }

      if (this.maxScroll > 0.0F) {
         float trackX = l.px() + l.panelW() - 6.0F;
         float thumbH = Math.max(24.0F, l.gridH() * (l.gridH() / this.contentHeight(l)));
         float thumbY = l.gridY() + (l.gridH() - thumbH) * (this.scroll / this.maxScroll);
         vg.rect(trackX, thumbY, 3.0F, thumbH, 1.5F, Colors.withAlpha(theme.accent(), 0.55F));
      }

      if (this.colorSetting != null && this.colorWidget != null) {
         this.renderColorPopup(vg, theme);
      } else {
         this.popupRect[0] = this.popupRect[1] = this.popupRect[2] = this.popupRect[3] = 0.0F;
      }
   }

   private void renderColorPopup(NVGRenderer vg, Theme theme) {
      this.colorWidget.setExpanded(true);
      float cardW = 220.0F;
      float titleH = 26.0F;
      float uiW = OverlayRenderer.uiWidth();
      float uiH = OverlayRenderer.uiHeight();
      float wx = (uiW - cardW) / 2.0F + 12.0F;
      float bodyH = this.colorWidget.height(vg);
      float cardH = titleH + bodyH + 12.0F;
      float cardX = (uiW - cardW) / 2.0F;
      float cardY = (uiH - cardH) / 2.0F;
      this.popupRect[0] = cardX;
      this.popupRect[1] = cardY;
      this.popupRect[2] = cardX + cardW;
      this.popupRect[3] = cardY + cardH;
      vg.rectGradient(cardX, cardY, cardW, cardH, 8.0F, theme.background(), theme.backgroundTo(), true);
      vg.rectOutline(cardX, cardY, cardW, cardH, 8.0F, 1.2F, Colors.withAlpha(theme.accentBright(), 0.55F));
      vg.text(this.colorTitle, cardX + 12.0F, cardY + 14.0F, 12.5F, theme.accentBright());
      this.colorWidget.setBounds(wx, cardY + titleH, cardW - 24.0F);
      this.colorWidget.render(vg, OverlayRenderer.uiMouseX(), OverlayRenderer.uiMouseY());
   }

   private int cellAt(float mx, float my, Layout l) {
      if (mx < l.gridX() || mx > l.gridX() + l.gridW() || my < l.gridY() || my > l.gridY() + l.gridH()) {
         return -1;
      }
      int col = (int) ((mx - l.gridX()) / l.cell());
      int row = (int) ((my - (l.gridY() - this.scroll)) / l.cell());
      if (col < 0 || col >= l.cols() || row < 0) {
         return -1;
      }
      int index = row * l.cols() + col;
      return index >= 0 && index < this.filtered.size() ? index : -1;
   }

   @Override
   public void removed() {
      UiCoords.invalidate();
   }

   private float ux(double guiX) {
      return UiCoords.fromGuiX(guiX);
   }

   private float uy(double guiY) {
      return UiCoords.fromGuiY(guiY);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
      float mx = this.ux(event.x());
      float my = this.uy(event.y());
      Layout l = this.layout();
      if (this.colorSetting != null) {
         if (inRect(mx, my, this.popupRect)) {
            this.colorWidget.mouseClicked(mx, my, event.button());
         } else {
            this.closeColor();
            UiSounds.select();
         }
         return true;
      }
      if (inRect(mx, my, this.closeRect)) {
         this.closePicker();
         return true;
      }
      if (inRect(mx, my, this.tabAllRect)) {
         if (this.viewTab != ViewTab.ALL) {
            this.viewTab = ViewTab.ALL;
            this.filterDirty = true;
            UiSounds.select();
         }
         return true;
      }
      if (inRect(mx, my, this.tabSelRect)) {
         if (this.viewTab != ViewTab.SELECTED) {
            this.viewTab = ViewTab.SELECTED;
            this.filterDirty = true;
            UiSounds.select();
         }
         return true;
      }
      if (inRect(mx, my, this.searchRect)) {
         this.searchFocused = true;
         UiSounds.select();
         return true;
      }
      this.searchFocused = false;
      if (mx < l.px() || mx > l.px() + l.panelW() || my < l.py() || my > l.py() + l.panelH()) {
         this.closePicker();
         return true;
      }
      int index = this.cellAt(mx, my, l);
      if (index >= 0) {
         PickerGrid.Cell cell = this.filtered.get(index);
         if (event.button() == 1) {
            this.openColor(cell.colorTarget(), cell.label());
         } else if (event.button() == 0) {
            boolean wasEnabled = cell.enabled();
            cell.toggle();
            UiSounds.toggle(cell.enabled());
            if (this.viewTab == ViewTab.SELECTED && wasEnabled && !cell.enabled()) {
               this.filterDirty = true;
            }
         }
      }
      return true;
   }

   private void openColor(ColorSetting target, String title) {
      if (target != null) {
         this.colorSetting = target;
         this.colorTitle = title;
         this.colorWidget = new ColorWidget(this.themes, target);
         this.colorWidget.setExpanded(true);
         this.searchFocused = false;
         UiSounds.select();
      }
   }

   private void closeColor() {
      this.colorSetting = null;
      this.colorTitle = null;
      this.colorWidget = null;
   }

   private void closePicker() {
      FerroeClient.config().save();
      UiSounds.guiClose();
      this.minecraft.setScreen(this.parent);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.colorSetting != null && this.colorWidget != null) {
         this.colorWidget.mouseDragged(this.ux(event.x()), this.uy(event.y()));
      }
      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.colorWidget != null) {
         this.colorWidget.mouseReleased();
      }
      return true;
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.colorSetting == null) {
         this.scroll = Math.clamp(this.scroll - (float) (scrollY * (double) this.layout().cell()), 0.0F, this.maxScroll);
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      if (this.colorSetting != null) {
         if (this.colorWidget != null && this.colorWidget.isListening()) {
            this.colorWidget.keyPressed(key);
            return true;
         }
         if (key == 256 || event.isEscape()) {
            this.closeColor();
            return true;
         }
         return true;
      }
      // Escape / X intent: always leave picker and return to ClickGUI.
      if (key == 256 || event.isEscape()) {
         this.closePicker();
         return true;
      }
      if (this.searchFocused) {
         if (key == 257 || key == 335) {
            this.searchFocused = false;
            this.searchSelectAll[0] = false;
            return true;
         }
         if (TextEditSupport.handleKey(this.search, 48, this.searchSelectAll, key)) {
            this.filterDirty = true;
            return true;
         }
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      if (this.colorSetting != null) {
         return true;
      }
      if (!this.searchFocused) {
         return true;
      }
      int before = this.search.length();
      TextEditSupport.handleChar(this.search, 48, this.searchSelectAll, event.codepoint());
      // Keep icon search charset tidy.
      StringBuilder clean = new StringBuilder();
      for (int i = 0; i < this.search.length(); ++i) {
         char c = Character.toLowerCase(this.search.charAt(i));
         if (c == ' ' || c == '_' || c == ':' || c == '/' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z') {
            clean.append(c);
         }
      }
      this.search.setLength(0);
      this.search.append(clean);
      if (this.search.length() != before) {
         this.filterDirty = true;
      }
      return true;
   }

   @Override
   public void onClose() {
      this.closePicker();
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   public void debugSetSearch(String query) {
      this.search.setLength(0);
      this.search.append(query);
      this.searchFocused = true;
      this.filterDirty = true;
      this.refreshFilter();
   }

   public void debugSetSelectedTab(boolean selected) {
      this.viewTab = selected ? ViewTab.SELECTED : ViewTab.ALL;
      this.filterDirty = true;
      this.refreshFilter();
   }

   public void debugOpenColor(int filteredIndex) {
      if (filteredIndex >= 0 && filteredIndex < this.filtered.size()) {
         PickerGrid.Cell cell = this.filtered.get(filteredIndex);
         this.openColor(cell.colorTarget(), cell.label());
      }
   }

   public int debugFilteredCount() {
      return this.filtered.size();
   }

   private static boolean inRect(float mx, float my, float[] r) {
      return mx >= r[0] && mx <= r[2] && my >= r[1] && my <= r[3];
   }

   private static record Layout(float px, float py, float panelW, float panelH, float gridX, float gridY, float gridW, float gridH, int cols, float cell, float icon) {
   }
}
