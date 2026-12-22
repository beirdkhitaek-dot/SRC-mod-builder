package dev.ferroe.gui.widget;

import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.ModeSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;

/** Single-row mode picker — compact tile on the right, click to cycle (LMB/RMB). */
public class ModeWidget extends SettingWidget {
   public static final float HEIGHT = 22.0F;
   private static final float FONT = 12.5F;
   private static final float BOX_H = 16.0F;
   private static final float BOX_RADIUS = 3.0F;
   private static final float PAD_X = 10.0F;
   private static final float MIN_BOX_W = 44.0F;
   private static final float MAX_BOX_RATIO = 0.52F;
   private final ModeSetting setting;
   private float hitBx;
   private float hitBy;
   private float hitBw;
   private float hitBh;

   public ModeWidget(ThemeManager themes, ModeSetting setting) {
      super(themes, setting);
      this.setting = setting;
   }

   public float height(NVGRenderer vg) {
      this.cacheHeight(HEIGHT);
      return HEIGHT;
   }

   private float boxWidth(NVGRenderer vg, String value) {
      float textW = vg.textWidth(value, FONT);
      float w = textW + PAD_X * 2.0F;
      w = Math.max(MIN_BOX_W, w);
      return Math.min(w, this.width * MAX_BOX_RATIO);
   }

   private void boxBounds(NVGRenderer vg, float[] out) {
      float cy = this.y + HEIGHT * 0.5F;
      String value = this.setting.get();
      float bw = this.boxWidth(vg, value);
      out[0] = this.x + this.width - bw;
      out[1] = cy - BOX_H * 0.5F;
      out[2] = bw;
      out[3] = BOX_H;
   }

   public void render(NVGRenderer vg, float mx, float my) {
      Theme theme = this.theme();
      float cy = this.y + HEIGHT * 0.5F;
      vg.text(this.setting.getName(), this.x, cy, FONT, theme.textMuted());

      String value = this.setting.get();
      float[] box = new float[4];
      this.boxBounds(vg, box);
      float bx = box[0];
      float by = box[1];
      float bw = box[2];
      float bh = box[3];
      this.hitBx = bx;
      this.hitBy = by;
      this.hitBw = bw;
      this.hitBh = bh;

      boolean hover = mx >= bx && mx <= bx + bw && my >= by && my <= by + bh;
      vg.rect(bx, by, bw, bh, BOX_RADIUS, theme.searchFieldFill());
      vg.rectOutline(bx, by, bw, bh, BOX_RADIUS, 0.65F,
            Colors.withAlpha(hover ? theme.borderHover() : theme.border(), hover ? 0.9F : 0.65F));

      float maxText = bw - PAD_X * 2.0F;
      float textW = vg.textWidth(value, FONT);
      float tx = bx + (bw - Math.min(textW, maxText)) * 0.5F;
      vg.textTruncated(value, tx, cy, FONT, theme.textPrimary(), maxText);
   }

   public boolean mouseClicked(float mx, float my, int button) {
      if (button != 0 && button != 1) {
         return false;
      }
      if (!this.contains(mx, my)) {
         return false;
      }
      if (this.setting.getModes().size() <= 1) {
         return false;
      }
      if (mx < this.hitBx || mx > this.hitBx + this.hitBw || my < this.hitBy || my > this.hitBy + this.hitBh) {
         return false;
      }
      if (button == 1) {
         this.setting.cycleBackward();
      } else {
         this.setting.cycle();
      }
      UiSounds.select();
      return true;
   }
}
