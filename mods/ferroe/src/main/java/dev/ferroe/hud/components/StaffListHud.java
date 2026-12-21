package dev.ferroe.hud.components;

import dev.ferroe.hud.HudComponent;
import dev.ferroe.hud.HudWash;
import dev.ferroe.module.modules.donut.StaffListModule;
import dev.ferroe.render.anim.Animation;
import dev.ferroe.render.anim.Easing;
import dev.ferroe.render.nanovg.NVGRenderer;
import dev.ferroe.module.modules.donut.StaffEntry;
import dev.ferroe.theme.Theme;
import dev.ferroe.theme.ThemeManager;
import dev.ferroe.util.Colors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Staff online — same shell as Keybinds HUD, no accent rails or row side bars. */
public class StaffListHud extends HudComponent {
   private static final float PAD = 8.0F;
   private static final float HEADER_H = 20.0F;
   private static final float ROW_H = 19.0F;
   private static final float ROW_GAP = 3.0F;
   private static final float ROW_PAD = 8.0F;
   private static final float FONT_HEADER = 12.5F;
   private static final float FONT_NAME = 11.0F;
   private static final float FONT_RANK = 9.0F;
   private static final float FONT_EMPTY = 11.0F;
   private static final float MIN_W = 100.0F;
   private static final float MAX_NAME_W = 128.0F;
   private static final float PING_W = 14.0F;
   private static final int GREEN = -11870592;
   private static final int YELLOW = -340971;
   private static final int RED = -495247;
   private final StaffListModule module;
   private final ThemeManager themes;
   private final Map<String, RowAnim> rows;

   public StaffListHud(StaffListModule module, ThemeManager themes) {
      super("staffList", 0.008F, 0.27F, module::isEnabled);
      this.rows = new LinkedHashMap<>();
      this.module = module;
      this.themes = themes;
   }

   private int shownCount(List<StaffEntry> staff) {
      return Math.min(staff.size(), Math.max(1, StaffListModule.MAX_ROWS));
   }

   private List<RowAnim> layoutRows(List<StaffEntry> staff) {
      int shown = this.shownCount(staff);
      Set<String> visible = new HashSet<>();

      for (int i = 0; i < shown && i < staff.size(); ++i) {
         StaffEntry e = staff.get(i);
         visible.add(e.name());
         RowAnim r = this.rows.get(e.name());
         if (r == null) {
            r = new RowAnim(e);
            this.rows.put(e.name(), r);
         } else {
            r.entry = e;
         }
         r.anim.setTarget(1.0F);
      }

      List<RowAnim> out = new ArrayList<>();
      for (int i = 0; i < shown && i < staff.size(); ++i) {
         out.add(this.rows.get(staff.get(i).name()));
      }

      Iterator<RowAnim> it = this.rows.values().iterator();
      while (it.hasNext()) {
         RowAnim r = it.next();
         if (!visible.contains(r.entry.name())) {
            r.anim.setTarget(0.0F);
            if (r.anim.value() <= 0.01F) {
               it.remove();
            } else {
               out.add(r);
            }
         }
      }
      return out;
   }

   private float rowWidth(NVGRenderer vg, StaffEntry e) {
      float w = ROW_PAD + Math.min(vg.textWidth(e.name(), FONT_NAME), MAX_NAME_W) + ROW_PAD;
      if (StaffListModule.SHOW_RANK && !e.rankLabel().isEmpty()) {
         w += 6.0F + vg.textWidth(e.rankLabel(), FONT_RANK);
      }
      if (StaffListModule.SHOW_PING) {
         w += PING_W + 4.0F;
      }
      return w;
   }

   @Override
   public float measureWidth(NVGRenderer vg) {
      List<StaffEntry> staff = this.module.staff();
      float w = MIN_W;
      w = Math.max(w, PAD * 2.0F + vg.textWidth("STAFF LIST", FONT_HEADER));
      for (RowAnim r : this.layoutRows(staff)) {
         w = Math.max(w, PAD * 2.0F + this.rowWidth(vg, r.entry));
      }
      if (staff.isEmpty()) {
         w = Math.max(w, PAD * 2.0F + ROW_PAD + vg.textWidth("No staff online", FONT_EMPTY) + ROW_PAD);
      }
      return w;
   }

   @Override
   public float measureHeight(NVGRenderer vg) {
      List<StaffEntry> staff = this.module.staff();
      if (staff.isEmpty()) {
         return PAD + HEADER_H + PAD + 18.0F + PAD;
      }
      float listH = 0.0F;
      for (RowAnim r : this.layoutRows(staff)) {
         listH += (ROW_H + ROW_GAP) * r.anim.value();
      }
      float h = PAD + HEADER_H + 6.0F + listH - ROW_GAP + PAD;
      if (staff.size() > this.shownCount(staff)) {
         h += 13.0F;
      }
      return h;
   }

   @Override
   public void render(NVGRenderer vg, float x, float y, float w, float h) {
      Theme theme = this.themes.current();
      List<StaffEntry> staff = this.module.staff();

      HudWash.listPanel(vg, x, y, w, h);

      float headerY = y + PAD + HEADER_H * 0.5F;
      String title = "STAFF LIST";
      vg.text(title, x + (w - vg.textWidth(title, FONT_HEADER)) / 2.0F, headerY, FONT_HEADER, theme.textPrimary());

      float rowY = y + PAD + HEADER_H + 6.0F;
      if (staff.isEmpty()) {
         vg.text("No staff online", x + (w - vg.textWidth("No staff online", FONT_EMPTY)) / 2.0F, rowY + 9.0F, FONT_EMPTY, theme.textMuted());
         return;
      }

      for (RowAnim r : this.layoutRows(staff)) {
         float t = Math.clamp(r.anim.value(), 0.0F, 1.0F);
         if (t <= 0.01F) {
            continue;
         }
         this.drawRow(vg, theme, r.entry, x + PAD, rowY, w - PAD * 2.0F, t);
         rowY += (ROW_H + ROW_GAP) * t;
      }

      int overflow = staff.size() - this.shownCount(staff);
      if (overflow > 0) {
         vg.text("+" + overflow + " more", x + PAD, rowY + 6.0F, FONT_RANK, theme.textDisabled());
      }
   }

   private void drawRow(NVGRenderer vg, Theme theme, StaffEntry e, float x, float y, float w, float t) {
      vg.save();
      vg.alpha(t);
      vg.translate((1.0F - t) * -8.0F, 0.0F);

      int fill = Colors.withAlpha(Colors.rgb(12, 12, 28), e.vanished() ? 0.35F : 0.42F);
      vg.rect(x, y, w, ROW_H, HudWash.ROW_RADIUS, fill);

      float cy = y + ROW_H * 0.5F;
      float tx = x + ROW_PAD;
      int nameColor = e.vanished() ? theme.textMuted() : theme.textPrimary();
      if (!e.vanished() && e.hasColor()) {
         nameColor = e.color();
      }
      float adv = vg.textTruncated(e.name(), tx, cy, FONT_NAME, nameColor, MAX_NAME_W);

      if (StaffListModule.SHOW_RANK && !e.rankLabel().isEmpty()) {
         int rankColor = e.hasColor() ? Colors.withAlpha(e.color(), 0.75F) : theme.textMuted();
         vg.text(e.rankLabel(), tx + adv + 6.0F, cy + 0.5F, FONT_RANK, rankColor);
      }

      if (StaffListModule.SHOW_PING) {
         this.drawPingBars(vg, x + w - ROW_PAD - PING_W, cy, e.latency(), theme);
      }

      vg.restore();
   }

   private void drawPingBars(NVGRenderer vg, float x, float cy, int latency, Theme theme) {
      int bars = latency < 0 ? 0 : (latency <= 80 ? 4 : (latency <= 150 ? 3 : (latency <= 300 ? 2 : (latency <= 600 ? 1 : 0))));
      int col = bars >= 3 ? GREEN : (bars == 2 ? YELLOW : RED);
      for (int i = 0; i < 4; ++i) {
         float bh = 2.0F + i * 2.0F;
         float bx = x + i * 3.0F;
         float by = cy + 4.0F - bh;
         int c = i < bars ? col : Colors.withAlpha(theme.textDisabled(), 0.45F);
         vg.rect(bx, by, 2.0F, bh, 0.5F, c);
      }
   }

   private static final class RowAnim {
      StaffEntry entry;
      final Animation anim;

      RowAnim(StaffEntry entry) {
         this.anim = new Animation(220.0F, 0.0F, Easing.EASE_OUT_CUBIC);
         this.entry = entry;
      }
   }
}
