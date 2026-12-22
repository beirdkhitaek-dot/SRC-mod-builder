package dev.ferroe.gui.widget;

import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.Setting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;

public abstract class SettingWidget {
   protected final ThemeManager themes;
   private final Setting boundSetting;
   protected float x;
   protected float y;
   protected float width;
   protected float cachedHeight = 22.0F;

   protected SettingWidget(ThemeManager themes, Setting boundSetting) {
      this.themes = themes;
      this.boundSetting = boundSetting;
   }

   public boolean isVisible() {
      return this.boundSetting == null || this.boundSetting.isVisible();
   }

   protected Theme theme() {
      return this.themes.current();
   }

   protected void cacheHeight(float height) {
      this.cachedHeight = height;
   }

   public float layoutHeight() {
      return this.cachedHeight;
   }

   public void setBounds(float x, float y, float width) {
      this.x = x;
      this.y = y;
      this.width = width;
   }

   public boolean contains(float mx, float my) {
      return mx >= this.x && mx <= this.x + this.width && my >= this.y && my <= this.y + this.cachedHeight;
   }

   public abstract float height(NVGRenderer var1);

   public abstract void render(NVGRenderer var1, float var2, float var3);

   public boolean mouseClicked(float mx, float my, int button) {
      return false;
   }

   public void mouseDragged(float mx, float my) {
   }

   public void mouseReleased() {
   }

   public boolean keyPressed(int keyCode) {
      return false;
   }

   public boolean charTyped(int codepoint) {
      return false;
   }

   public boolean isListening() {
      return false;
   }

   public boolean isDragging() {
      return false;
   }
}
