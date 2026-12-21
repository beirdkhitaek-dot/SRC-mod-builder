package dev.ferroe.gui.panel;

import dev.ferroe.gui.ClickGuiState;
import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.render.nanovg.NVGIcons;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.ThemeManager;
import java.util.ArrayList;
import java.util.List;

public class CategoryPanel extends Panel {
   private static final float ENTRY_GAP = 3.0F;
   private static final float ENTRY_WIDTH = 198.0F;
   private final Category category;
   private final List<ModuleEntry> entries = new ArrayList<>();

   public CategoryPanel(Category category, ModuleManager modules, ThemeManager themes, ClickGuiState state) {
      super(themes, state.panel(category.name()));
      this.category = category;
      for (Module module : modules.inCategory(category)) {
         this.entries.add(new ModuleEntry(module, themes, state));
      }
   }

   private List<ModuleEntry> visibleEntries() {
      return this.entries;
   }

   protected String title() {
      return this.category.getDisplayName();
   }

   protected int icon() {
      return NVGIcons.get(this.category);
   }

   /** Ensure widget heights use the real row width before measuring panel body. */
   private void prepareMeasure() {
      for (ModuleEntry entry : this.visibleEntries()) {
         entry.setBounds(this.layoutX() + 6.0F, 0.0F, ENTRY_WIDTH);
      }
   }

   protected float contentHeight(NVGRenderer vg) {
      this.prepareMeasure();
      float h = 12.0F;
      for (ModuleEntry entry : this.visibleEntries()) {
         h += entry.height(vg) + ENTRY_GAP;
      }
      return h - ENTRY_GAP;
   }

   protected void renderContent(NVGRenderer vg, float startY, float mx, float my, float viewTop, float viewBottom) {
      float rowY = startY;
      for (ModuleEntry entry : this.visibleEntries()) {
         float h = entry.height(vg);
         entry.setBounds(this.layoutX() + 6.0F, rowY, ENTRY_WIDTH);
         if (rowY + h >= viewTop - 20.0F && rowY <= viewBottom + 20.0F) {
            float fade = this.edgeFade(rowY, rowY + h, viewTop, viewBottom);
            entry.render(vg, mx, my, fade);
         }
         rowY += h + ENTRY_GAP;
      }
   }

   public void collapseAllEntries() {
      for (ModuleEntry entry : this.visibleEntries()) {
         entry.collapseVisuals();
      }
   }

   public boolean mouseClicked(float mx, float my, int button) {
      NVGRenderer vg = NVGRenderer.get();
      float startY = this.layoutY() + 38.0F + 6.0F - this.contentScroll();
      float rowY = startY;
      // Headers bottom-up so toggles win over expanded settings above.
      List<ModuleEntry> visible = this.visibleEntries();
      float[] rowYs = new float[visible.size()];
      float[] rowHs = new float[visible.size()];
      for (int i = 0; i < visible.size(); i++) {
         ModuleEntry entry = visible.get(i);
         float h = entry.height(vg);
         entry.setBounds(this.layoutX() + 6.0F, rowY, ENTRY_WIDTH);
         rowYs[i] = rowY;
         rowHs[i] = h;
         rowY += h + ENTRY_GAP;
      }
      for (int i = visible.size() - 1; i >= 0; --i) {
         ModuleEntry entry = visible.get(i);
         entry.setBounds(this.layoutX() + 6.0F, rowYs[i], ENTRY_WIDTH);
         if (entry.mouseClickedHeader(mx, my, button)) {
            return true;
         }
      }
      for (int i = visible.size() - 1; i >= 0; --i) {
         ModuleEntry entry = visible.get(i);
         entry.setBounds(this.layoutX() + 6.0F, rowYs[i], ENTRY_WIDTH);
         if (entry.mouseClickedSettings(mx, my, button)) {
            return true;
         }
      }
      return false;
   }

   public void mouseDragged(float mx, float my) {
      for (ModuleEntry entry : this.visibleEntries()) {
         entry.mouseDragged(mx, my);
      }
   }

   public void mouseReleased() {
      for (ModuleEntry entry : this.visibleEntries()) {
         entry.mouseReleased();
      }
   }

   public boolean keyPressed(int keyCode) {
      for (ModuleEntry entry : this.visibleEntries()) {
         if (entry.keyPressed(keyCode)) {
            return true;
         }
      }
      return false;
   }

   public boolean charTyped(int codepoint) {
      for (ModuleEntry entry : this.visibleEntries()) {
         if (entry.charTyped(codepoint)) {
            return true;
         }
      }
      return false;
   }

   public boolean isListening() {
      for (ModuleEntry entry : this.visibleEntries()) {
         if (entry.isListening()) {
            return true;
         }
      }
      return false;
   }

   public boolean isDraggingWidget() {
      for (ModuleEntry entry : this.visibleEntries()) {
         if (entry.isDraggingWidget()) {
            return true;
         }
      }
      return false;
   }
}
