package dev.ferroe.gui.widget;

import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;

public class BooleanWidget extends SettingWidget {
   public static final float HEIGHT = 22.0F;
   private static final float BOX = 14.0F;
   private final BooleanSetting setting;
   private final Animation fill = new Animation(150.0F, 0.0F);

   public BooleanWidget(ThemeManager themes, BooleanSetting setting) {
      super(themes, setting);
      this.setting = setting;
      this.fill.snapTo((Boolean)setting.get() ? 1.0F : 0.0F);
   }

   public float height(NVGRenderer vg) {
      this.cacheHeight(22.0F);
      return 22.0F;
   }

   public void render(NVGRenderer vg, float mx, float my) {
      Theme theme = this.theme();
      float cy = this.y + 11.0F;
      this.fill.setTarget((Boolean)this.setting.get() ? 1.0F : 0.0F);
      float t = this.fill.value();
      boolean rowHover = mx >= this.x && mx <= this.x + this.width && my >= this.y && my <= this.y + HEIGHT;
      vg.text(this.setting.getName(), this.x, cy, 12.5F, rowHover ? theme.textPrimary() : theme.textMuted());

      float bx = this.x + this.width - BOX;
      float by = cy - 7.0F;
      boolean boxHover = mx >= bx && mx <= bx + BOX && my >= by && my <= by + BOX;
      int trackOff = Colors.withAlpha(theme.toggleTrackOff(), 0.95F);
      int trackOn = theme.accent();
      int track = Colors.lerp(trackOff, trackOn, t);
      if (boxHover) {
         if (t < 0.5F) {
            track = Colors.lerp(track, Colors.lerp(trackOff, theme.borderHover(), 0.55F), 0.28F);
         } else {
            track = Colors.lerp(track, theme.accentBright(), 0.14F);
         }
      }
      vg.rect(bx, by, BOX, BOX, 3.5F, track);
      vg.rectOutline(bx, by, BOX, BOX, 3.5F, 0.55F,
            Colors.lerp(Colors.withAlpha(theme.border(), 0.85F), Colors.withAlpha(theme.accent(), 0.72F), t));
   }

   public boolean mouseClicked(float mx, float my, int button) {
      if (button == 0 && this.contains(mx, my)) {
         this.setting.toggle();
         UiSounds.checkbox((Boolean)this.setting.get());
         return true;
      } else {
         return false;
      }
   }
}
