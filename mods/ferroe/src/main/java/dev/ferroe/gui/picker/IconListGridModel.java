package dev.ferroe.gui.picker;

import dev.ferroe.settings.ColorSetting;
import dev.ferroe.settings.IconListSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

public final class IconListGridModel implements PickerGrid {
   private final IconListSetting setting;
   private List cells;

   public IconListGridModel(IconListSetting setting) {
      this.setting = setting;
   }

   public String title() {
      return this.setting.getName();
   }

   public long activeCount() {
      return this.setting.enabledCount();
   }

   public List cells() {
      if (this.cells == null) {
         List<PickerGrid.Cell> out = new ArrayList(this.setting.entries().size());

         for(IconListSetting.Entry entry : this.setting.entries()) {
            out.add(new EntryCell(entry));
         }

         this.cells = out;
      }

      return this.cells;
   }

   private static final class EntryCell implements PickerGrid.Cell {
      private final IconListSetting.Entry entry;
      private final net.minecraft.world.item.ItemStack icon;

      EntryCell(IconListSetting.Entry entry) {
         this.entry = entry;
         this.icon = new net.minecraft.world.item.ItemStack(entry.icon());
      }

      public net.minecraft.world.item.ItemStack icon() {
         return this.icon;
      }

      public String label() {
         return this.entry.label();
      }

      public boolean matches(String lowerQuery) {
         return this.entry.matches(lowerQuery);
      }

      public boolean tracked() {
         return true;
      }

      public boolean enabled() {
         return (Boolean)this.entry.enabled.get();
      }

      public boolean selected() {
         return (Boolean)this.entry.enabled.get();
      }

      public int color() {
         return (Integer)this.entry.color.get();
      }

      public void toggle() {
         this.entry.enabled.toggle();
      }

      public ColorSetting colorTarget() {
         return this.entry.color;
      }
   }
}
