package dev.ferroe.gui.picker;

import dev.ferroe.settings.ColorSetting;
import java.util.List;
import net.minecraft.world.item.ItemStack;

public interface PickerGrid {
   String title();

   long activeCount();

   List<Cell> cells();

   public interface Cell {
      net.minecraft.world.item.ItemStack icon();

      String label();

      boolean matches(String var1);

      boolean tracked();

      boolean enabled();

      boolean selected();

      int color();

      void toggle();

      ColorSetting colorTarget();
   }
}
