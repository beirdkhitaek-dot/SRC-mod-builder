package dev.ferroe.gui.widget;

import dev.ferroe.gui.ClickGuiScreen;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.settings.BlockListSetting;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import dev.ferroe.util.UiSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public class BlockListWidget extends SettingWidget {
   private static final float PICK_W = 48.0F;
   private static final float PICK_H = 18.0F;

   private final BlockListSetting setting;

   public BlockListWidget(ThemeManager themes, BlockListSetting setting) {
      super(themes, setting);
      this.setting = setting;
   }

   @Override
   public float height(NVGRenderer vg) {
      this.cacheHeight(36.0F);
      return 36.0F;
   }

   @Override
   public void render(NVGRenderer vg, float mx, float my) {
      Theme theme = this.theme();
      vg.text(this.setting.getName(), this.x, this.y + 11.0F, 12.5F, theme.textMuted());

      float rowY = this.y + 27.0F;
      float pickX = this.x + this.width - PICK_W;
      float pickY = rowY - PICK_H / 2.0F;

      // Count what is actually on, not how many entries exist. Turning a block
      // off in the picker keeps its Target around to hold the chosen colour, so
      // size() counts blocks that are switched off and render nothing — which is
      // why this read "2 selected" over an empty picker.
      long active = this.setting.enabledCount();
      String count = active == 0 ? "None selected" : active + " selected";
      float countMax = Math.max(40.0F, pickX - this.x - 8.0F);
      vg.textTruncated(count, this.x, rowY, 10.5F, theme.textDisabled(), countMax);

      boolean hovered = mx >= pickX && mx <= pickX + PICK_W && my >= pickY && my <= pickY + PICK_H;
      vg.rectGradient(pickX, pickY, PICK_W, PICK_H, PICK_H / 2.0F,
            hovered ? Colors.lighten(theme.headerTop(), 0.06F) : theme.headerTop(),
            hovered ? Colors.lighten(theme.headerBottom(), 0.06F) : theme.headerBottom(), true);
      vg.rectOutline(pickX, pickY, PICK_W, PICK_H, PICK_H / 2.0F, 1.1F,
            Colors.withAlpha(hovered ? theme.accentBright() : theme.accent(), hovered ? 0.9F : 0.4F));
      String label = "Pick";
      float tw = vg.textWidth(label, 12.0F);
      vg.textGradient(label, pickX + (PICK_W - tw) / 2.0F, pickY + PICK_H / 2.0F, 12.0F, theme.accentBright(), theme.accent());
   }

   @Override
   public boolean mouseClicked(float mx, float my, int button) {
      if (button == 0 && this.contains(mx, my)) {
         Screen screen = Minecraft.getInstance().screen;
         if (screen instanceof ClickGuiScreen gui) {
            gui.openBlockPicker(this.setting);
            UiSounds.select();
            return true;
         }
      }
      return false;
   }
}
