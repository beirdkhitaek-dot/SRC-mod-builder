package dev.ferroe.module.modules.donut;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import java.util.List;
import java.util.Set;

public class StaffListModule extends Module {
   /** Universal DonutSMP staff detection — not exposed in module settings. */
   public static final String DETECT_MODE = StaffDetector.MODE_STAR_RANK;
   public static final boolean FONT_ICONS = true;
   public static final boolean SHOW_RANK = true;
   public static final boolean SHOW_PING = false;
   public static final boolean SHOW_VANISHED = true;
   public static final int MAX_ROWS = 6;

   public final StaffTracker tracker;

   public StaffListModule() {
      super("Staff List", "Lists online staff on the HUD (DonutSMP coloured-star detection)", Category.DONUT);
      this.tracker = new StaffTracker(this);
   }

   @Override
   protected void onEnable() {
      this.tracker.reset();
   }

   @Override
   protected void onDisable() {
      this.tracker.clear();
   }

   @Override
   public void onTick() {
      this.tracker.tick();
   }

   public List<StaffEntry> staff() {
      return this.tracker.current();
   }

   public StaffDetector.DetectConfig detectConfig() {
      return new StaffDetector.DetectConfig(
            DETECT_MODE,
            Set.of(),
            StaffDetector.DEFAULT_RANK_KEYWORDS,
            StaffDetector.DEFAULT_SYMBOLS,
            FONT_ICONS,
            SHOW_VANISHED);
   }
}
