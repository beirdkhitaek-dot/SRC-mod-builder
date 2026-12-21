package dev.ferroe.gui.widget;

import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.IconListSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public class IconListWidget extends SettingWidget {
   private final IconListSetting setting;

   public IconListWidget(ThemeManager themes, IconListSetting setting) {
      super(themes, setting);
      this.setting = setting;
   }

   public float height(NVGRenderer vg) {
      this.cacheHeight(26.0F);
      return 26.0F;
   }

   public void render(NVGRenderer vg, float mx, float my) {
      Theme theme = this.theme();
      float cy = this.y + 13.0F;
      float bw = 52.0F;
      float bh = 18.0F;
      float bx = this.x + this.width - bw;
      float by = cy - bh / 2.0F;
      String count = this.setting.enabledCount() + "/" + this.setting.size();
      float countW = vg.textWidth(count, 11.0F);
      float labelMax = Math.max(24.0F, bx - this.x - countW - 14.0F);
      vg.textTruncated(this.setting.getName(), this.x, cy, 12.5F, theme.textMuted(), labelMax);
      vg.text(count, bx - 8.0F - countW, cy, 11.0F, theme.textDisabled());
      boolean hovered = mx >= bx && mx <= bx + bw && my >= by && my <= by + bh;
      vg.rectGradient(bx, by, bw, bh, bh / 2.0F,
            hovered ? Colors.lighten(theme.headerTop(), 0.06F) : theme.headerTop(),
            hovered ? Colors.lighten(theme.headerBottom(), 0.06F) : theme.headerBottom(), true);
      vg.rectOutline(bx, by, bw, bh, bh / 2.0F, 1.1F, Colors.withAlpha(hovered ? theme.accentBright() : theme.accent(), hovered ? 0.9F : 0.4F));
      String label = "Pick";
      float tw = vg.textWidth(label, 12.0F);
      vg.textGradient(label, bx + (bw - tw) / 2.0F, by + bh / 2.0F, 12.0F, theme.accentBright(), theme.accent());
   }

   public boolean mouseClicked(float mx, float my, int button) {
      if (button == 0 && this.contains(mx, my)) {
         Screen screen = Minecraft.getInstance().screen;
         if (screen instanceof ClickGuiScreen gui) {
            gui.openIconPicker(this.setting);
            UiSounds.select();
            return true;
         }
      }
      return false;
   }
}
