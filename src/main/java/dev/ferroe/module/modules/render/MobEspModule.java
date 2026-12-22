package dev.ferroe.module.modules.render;

import dev.ferroe.module.Category;
import dev.ferroe.module.Module;
import dev.ferroe.settings.BooleanSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.util.Colors;

public class MobEspModule extends Module {
   /** Red-orange hostile default (not pink — that collides with block colours). */
   public static final int DEFAULT_HOSTILE = Colors.rgb(232, 84, 32);
   public static final int DEFAULT_PASSIVE = Colors.rgb(74, 222, 128);

   public final ColorSetting hostile = (ColorSetting)this.addSetting(new ColorSetting("Hostile", "Hostile color", DEFAULT_HOSTILE));
   public final ColorSetting passive = (ColorSetting)this.addSetting(new ColorSetting("Passive", "Passive color", DEFAULT_PASSIVE));
   public final BooleanSetting passiveToo = (BooleanSetting)this.addSetting(new BooleanSetting("Passive Too", "Include passive mobs", false));
   public final BooleanSetting tracers = (BooleanSetting)this.addSetting(new BooleanSetting("Tracers", "Draw lines from the crosshair to each mob", false));

   public MobEspModule() {
      super("Mob ESP", "Highlights hostile mobs", Category.RENDER);
   }

   /** If a saved color still matches a legacy pink default, bump it to the current default. */
   public void migrateLegacyDefaults() {
      migratePink(this.hostile, DEFAULT_HOSTILE);
   }

   private static void migratePink(ColorSetting setting, int newDefault) {
      int rgb = setting.get() & 0xFFFFFF;
      if (rgb == (Colors.LEGACY_PINK & 0xFFFFFF) || rgb == (Colors.LEGACY_PINK_SOFT & 0xFFFFFF)) {
         setting.set(newDefault);
      }
   }
}
