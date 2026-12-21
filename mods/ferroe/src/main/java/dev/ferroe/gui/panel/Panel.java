package dev.ferroe.gui.panel;

import dev.ferroe.gui.ClickGuiState;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;

public abstract class Panel {
   public static final float WIDTH = 210.0F;
   public static final float HEADER_H = 38.0F;
   public static final float RADIUS = 12.0F;
   protected static final float CONTENT_PAD = 6.0F;
   private static final float FADE_ZONE = 16.0F;
   protected final ThemeManager themes;
   protected final ClickGuiState.PanelState ps;
   private final Animation open;
   private final Animation scroll = new Animation(200.0F, 0.0F);
   private float maxScroll;
   private boolean headerHovered;
   private float layoutUiWidth = -1.0F;
   private float layoutUiHeight = -1.0F;
   private float drawX;
   private float drawY;

   protected Panel(ThemeManager themes, ClickGuiState.PanelState ps) {
      this.themes = themes;
      this.ps = ps;
      this.open = new Animation(200.0F, ps.collapsed ? 0.0F : 1.0F);
   }

   protected Theme theme() {
      return this.themes.current();
   }

   public float x() {
      return this.layoutUiWidth > 0.0F ? this.drawX : this.ps.x;
   }

   public float y() {
      return this.layoutUiHeight > 0.0F ? this.drawY : this.ps.y;
   }

   protected float layoutX() {
      return this.x();
   }

   protected float layoutY() {
      return this.y();
   }

   public void moveTo(float x, float y) {
      this.ps.x = x;
      this.ps.y = y;
      // Keep draw coords in sync while dragging so the next frame does not
      // briefly show the previous clamped position (feels like lag).
      if (this.layoutUiWidth > 0.0F && this.layoutUiHeight > 0.0F
            && this.layoutUiWidth >= SANE_UI_SIZE && this.layoutUiHeight >= SANE_UI_SIZE) {
         this.drawX = Math.clamp(x, -170.0F, this.layoutUiWidth - 40.0F);
         this.drawY = Math.clamp(y, 0.0F, this.layoutUiHeight - 38.0F);
      } else {
         this.drawX = x;
         this.drawY = y;
      }
   }

   /** Stored panel origin (not the viewport-clamped draw position). */
   public float rawX() {
      return this.ps.x;
   }

   public float rawY() {
      return this.ps.y;
   }

   /** Hit test for the −/+ collapse control on the header. */
   public boolean collapseGlyphHit(float mx, float my) {
      if (!this.headerHit(mx, my)) {
         return false;
      }
      float cx = this.layoutX() + WIDTH - 20.0F;
      float cy = this.layoutY() + HEADER_H * 0.5F;
      return Math.abs(mx - cx) <= 11.0F && Math.abs(my - cy) <= 12.0F;
   }

   public void toggleCollapsed() {
      this.ps.collapsed = !this.ps.collapsed;
      this.open.setTarget(this.ps.collapsed ? 0.0F : 1.0F);
   }

   protected abstract String title();

   protected int icon() {
      return -1;
   }

   /** Optional pill shown in the header (e.g. module count). */
   protected String headerBadge() {
      return null;
   }

   protected abstract float contentHeight(NVGRenderer var1);

   protected abstract void renderContent(NVGRenderer var1, float var2, float var3, float var4, float var5, float var6);

   protected float maxViewHeight(float uiHeight) {
      return Math.max(60.0F, uiHeight - this.layoutY() - 38.0F - 24.0F);
   }

   protected float viewHeight(NVGRenderer vg, float uiHeight) {
      return Math.min(this.contentHeight(vg), this.maxViewHeight(uiHeight)) * this.open.value();
   }

   public float totalHeight(NVGRenderer vg, float uiHeight) {
      return 38.0F + this.viewHeight(vg, uiHeight);
   }

   protected float edgeFade(float rowTop, float rowBottom, float viewTop, float viewBottom) {
      float fadeTop = Math.clamp((rowBottom - viewTop) / 16.0F, 0.0F, 1.0F);
      float fadeBottom = Math.clamp((viewBottom - rowTop) / 16.0F, 0.0F, 1.0F);
      return Math.min(fadeTop, fadeBottom);
   }

   protected float contentScroll() {
      return this.scroll.value();
   }

   /**
    * Minimum viewport that counts as a real window. Launching minimised reports a
    * near-zero size for the first frames.
    */
   private static final float SANE_UI_SIZE = 200.0F;

   /** Compute draw positions for this frame without mutating stored panel coords. */
   public void beginLayout(float uiWidth, float uiHeight) {
      this.layoutUiWidth = uiWidth;
      this.layoutUiHeight = uiHeight;
      if (uiWidth < SANE_UI_SIZE || uiHeight < SANE_UI_SIZE) {
         this.drawX = this.ps.x;
         this.drawY = this.ps.y;
         return;
      }
      this.drawX = Math.clamp(this.ps.x, -170.0F, uiWidth - 40.0F);
      this.drawY = Math.clamp(this.ps.y, 0.0F, uiHeight - 38.0F);
   }

   public void render(NVGRenderer vg, float mx, float my, float uiWidth, float uiHeight) {
      this.beginLayout(uiWidth, uiHeight);
      Theme theme = this.theme();
      float px = this.drawX;
      float py = this.drawY;
      float viewH = this.viewHeight(vg, uiHeight);
      boolean hasBody = viewH > 0.5F;
      boolean hoveredNow = this.headerHit(mx, my);
      if (hoveredNow && !this.headerHovered) {
         UiSounds.hover();
      }

      this.headerHovered = hoveredNow;
      float totalH = 38.0F + viewH;
      float hoverT = hoveredNow ? 1.0F : 0.0F;
      float bodyBottomR = 12.0F;

      if (hasBody) {
         vg.rectVaryingGradient(px, py + 38.0F, 210.0F, viewH,
               0.0F, 0.0F, bodyBottomR, bodyBottomR, theme.surfaceBody(), theme.surfaceBody());
      }

      float headerBottomR = hasBody ? 0.0F : 12.0F;
      vg.rectVaryingGradient(px, py, 210.0F, 38.0F,
            12.0F, 12.0F, headerBottomR, headerBottomR, theme.surfaceHeader(), theme.surfaceHeader());
      vg.rectOutline(px + 0.5F, py + 0.5F, 209.0F, totalH - 1.0F, 12.0F, 0.7F,
            Colors.lerp(theme.border(), theme.borderHover(), hoverT * 0.5F));
      if (hasBody) {
         vg.line(px, py + 38.0F, px + 210.0F, py + 38.0F, 0.75F, theme.divider());
      }

      float headerCy = py + HEADER_H * 0.5F;
      float textX = px + 14.0F;
      int iconHandle = this.icon();
      if (iconHandle > 0) {
         float iconSize = 15.0F;
         float iconX = px + 10.0F;
         float iconY = headerCy - iconSize * 0.5F - 0.5F;
         int iconColor = hoveredNow ? theme.iconColorHover() : theme.iconColor();
         vg.image(iconHandle, iconX, iconY, iconSize, iconSize, iconColor);
         textX = px + 32.0F;
      }

      vg.text(this.title(), textX, headerCy, 15.5F, theme.textPrimary());
      this.drawCollapseGlyph(vg, theme, px + WIDTH - 20.0F, headerCy, this.ps.collapsed);
      if (hasBody) {
         float viewTop = py + 38.0F;
         float viewBottom = viewTop + viewH;
         this.maxScroll = Math.max(0.0F, this.contentHeight(vg) - this.maxViewHeight(uiHeight));
         this.scroll.setTarget(Math.clamp(this.scroll.getTarget(), 0.0F, this.maxScroll));
         vg.save();
         vg.scissor(px, viewTop, 210.0F, viewH);
         this.renderContent(vg, viewTop + 6.0F - this.contentScroll(), mx, my, viewTop, viewBottom);
         vg.restore();
      }

   }

   public boolean headerHit(float mx, float my) {
      float px = this.layoutX();
      float py = this.layoutY();
      return mx >= px && mx <= px + 210.0F && my >= py && my <= py + 38.0F;
   }

   public boolean bodyHit(NVGRenderer vg, float mx, float my, float uiHeight) {
      if (this.ps.collapsed) {
         return false;
      }
      float viewH = this.viewHeight(vg, uiHeight);
      if (viewH <= 0.5F) {
         return false;
      }
      float px = this.layoutX();
      float py = this.layoutY();
      return mx >= px && mx <= px + 210.0F && my >= py + 38.0F && my <= py + 38.0F + viewH;
   }

   public void onScroll(double amount) {
      if (!(this.maxScroll <= 0.0F)) {
         this.scroll.setTarget(Math.clamp(this.scroll.getTarget() - (float)amount * 38.0F, 0.0F, this.maxScroll));
      }
   }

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

   public boolean isDraggingWidget() {
      return false;
   }

   private void drawCollapseGlyph(NVGRenderer vg, Theme theme, float cx, float cy, boolean collapsed) {
      int color = this.headerHovered ? theme.textPrimary() : theme.textMuted();
      float arm = 4.7F;
      float thick = 1.8F;
      vg.rect(cx - arm, cy - thick * 0.5F, arm * 2.0F, thick, 1.0F, color);
      if (collapsed) {
         vg.rect(cx - thick * 0.5F, cy - arm, thick, arm * 2.0F, 1.0F, color);
      }
   }
}
