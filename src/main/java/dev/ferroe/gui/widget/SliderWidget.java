package dev.ferroe.gui.widget;

import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.SliderSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;

public class SliderWidget extends SettingWidget {
   public static final float HEIGHT = 27.0F;
   private static final float BAR_HEIGHT = 5.0F;
   private static final float KNOB_RADIUS = 5.0F;
   private final SliderSetting setting;
   private final Animation fill = new Animation(90.0F, 0.0F);
   private boolean dragging;

   public SliderWidget(ThemeManager themes, SliderSetting setting) {
      super(themes, setting);
      this.setting = setting;
      this.fill.snapTo((float)setting.getNormalized());
   }

   public float height(NVGRenderer vg) {
      this.cacheHeight(27.0F);
      return 27.0F;
   }

   @Override
   public boolean isDragging() {
      return this.dragging;
   }

   public void render(NVGRenderer vg, float mx, float my) {
      Theme theme = this.theme();
      float textY = this.y + 8.0F;
      vg.text(this.setting.getName(), this.x, textY, 12.5F, theme.textMuted());
      String value = this.setting.formatValue();
      vg.text(value, this.x + this.width - vg.textWidth(value, 12.5F), textY, 12.5F, theme.textPrimary());
      float barY = this.barY();
      boolean barHover = mx >= this.x && mx <= this.x + this.width && my >= barY - 4.0F && my <= barY + BAR_HEIGHT + 4.0F;
      this.fill.setTarget((float)this.setting.getNormalized());
      float t = Math.clamp(this.fill.value(), 0.0F, 1.0F);
      vg.rect(this.x, barY, this.width, BAR_HEIGHT, 2.5F, theme.sliderTrack());
      float fillW = Math.max(BAR_HEIGHT, t * this.width);
      vg.rect(this.x, barY, fillW, BAR_HEIGHT, 2.5F, theme.accent());
      float knobX = this.knobX(t);
      vg.circle(knobX, barY + BAR_HEIGHT * 0.5F, KNOB_RADIUS, -1);
   }

   public boolean mouseClicked(float mx, float my, int button) {
      if (button == 0 && this.hitSlider(mx, my)) {
         this.dragging = true;
         this.applyMouse(mx);
         return true;
      } else {
         return false;
      }
   }

   public void mouseDragged(float mx, float my) {
      if (this.dragging) {
         this.applyMouse(mx);
      }
   }

   public void mouseReleased() {
      this.dragging = false;
   }

   private float barY() {
      return this.y + HEIGHT - BAR_HEIGHT - 5.0F;
   }

   private float knobX(float t) {
      return this.x + t * Math.max(0.0F, this.width - KNOB_RADIUS * 2.0F) + KNOB_RADIUS;
   }

   private boolean hitSlider(float mx, float my) {
      if (mx < this.x - 2.0F || mx > this.x + this.width + 2.0F) {
         return false;
      }
      float barY = this.barY();
      return my >= this.y + 4.0F && my <= barY + BAR_HEIGHT + KNOB_RADIUS + 4.0F;
   }

   private void applyMouse(float mx) {
      if (this.width <= 0.0F) {
         return;
      }
      double before = this.setting.get();
      float t = Math.clamp((mx - this.x) / this.width, 0.0F, 1.0F);
      this.setting.setNormalized(t);
      if (this.setting.get() != before) {
         UiSounds.sliderTick((float)this.setting.getNormalized());
      }
   }
}
