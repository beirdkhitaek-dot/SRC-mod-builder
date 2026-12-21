package dev.ferroe.gui.widget;

import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.StringSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import net.minecraft.client.Minecraft;

public class StringWidget extends SettingWidget {
   private static final float HEIGHT = 34.0F;
   private static final float BOX_H = 20.0F;
   private static final float BOX_RADIUS = 3.0F;
   private static final float FONT = 12.0F;
   private final StringSetting setting;

   public StringWidget(ThemeManager themes, StringSetting setting) {
      super(themes, setting);
      this.setting = setting;
   }

   public float height(NVGRenderer vg) {
      this.cacheHeight(HEIGHT);
      return HEIGHT;
   }

   public void render(NVGRenderer vg, float mx, float my) {
      Theme theme = this.theme();
      vg.text(this.setting.getName(), this.x, this.y + 8.0F, 12.5F, theme.textMuted());
      float bx = this.x;
      float by = this.y + 14.0F;
      float bw = this.width;
      boolean hover = mx >= bx && mx <= bx + bw && my >= by && my <= by + BOX_H;
      vg.rect(bx, by, bw, BOX_H, BOX_RADIUS, Colors.withAlpha(-16777216, hover ? 0.55F : 0.42F));
      vg.rectOutline(bx, by, bw, BOX_H, BOX_RADIUS, 1.1F,
            Colors.withAlpha(hover ? theme.accentBright() : theme.accent(), hover ? 0.75F : 0.35F));
      String value = (String) this.setting.get();
      if (value.isEmpty()) {
         vg.textTruncated(this.setting.getPlaceholder(), bx + 8.0F, by + BOX_H / 2.0F, FONT, theme.textDisabled(), bw - 16.0F);
      } else {
         vg.textTruncated(value, bx + 8.0F, by + BOX_H / 2.0F, FONT, theme.textPrimary(), bw - 16.0F);
      }
   }

   public boolean mouseClicked(float mx, float my, int button) {
      if (button != 0 || !this.contains(mx, my) || my < this.y + 12.0F) {
         return false;
      }
      if (Minecraft.getInstance().screen instanceof ClickGuiScreen gui) {
         gui.openStringEdit(this.setting);
         UiSounds.select();
         return true;
      }
      return false;
   }
}
