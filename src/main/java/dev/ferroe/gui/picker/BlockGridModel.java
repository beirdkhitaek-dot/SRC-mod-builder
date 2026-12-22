package dev.ferroe.gui.picker;
import dev.ferroe.settings.BlockListSetting;
import dev.ferroe.settings.ColorSetting;
import dev.ferroe.util.BlockEspColors;
import dev.ferroe.util.BlockPickerFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntSupplier;
import net.minecraft.world.item.ItemStack;

public final class BlockGridModel implements PickerGrid {
   private final BlockListSetting setting;
   private final IntSupplier defaultColor;
   private final String title;
   private List<PickerGrid.Cell> cells;

   public BlockGridModel(BlockListSetting setting, IntSupplier defaultColor, String title) {
      this.setting = setting;
      this.defaultColor = defaultColor;
      this.title = title;
   }

   public String title() {
      return this.title;
   }

   public long activeCount() {
      return this.setting.enabledCount();
   }

   public List<PickerGrid.Cell> cells() {
      if (this.cells == null) {
         List<PickerGrid.Cell> out = new ArrayList<>(BlockPickerFilter.pickableBlocks().size() + this.setting.size());
         java.util.Set<net.minecraft.world.level.block.Block> seen = new java.util.HashSet<>();

         // Anything already on the list gets a cell first, whatever the curated
         // grid thinks of it. The filter drops technical blocks and collapses
         // blocks that share an item, so a target it excludes would otherwise be
         // counted by the setting yet impossible to see or switch off here.
         for (BlockListSetting.Target target : this.setting.targets()) {
            if (target.block() != null && seen.add(target.block())) {
               out.add(new BlockCell(target.block()));
            }
         }
         for (net.minecraft.world.level.block.Block block : BlockPickerFilter.pickableBlocks()) {
            if (seen.add(block)) {
               out.add(new BlockCell(block));
            }
         }

         this.cells = out;
      }

      return this.cells;
   }

   private final class BlockCell implements PickerGrid.Cell {
      private final net.minecraft.world.level.block.Block block;
      private final String search;
      private net.minecraft.world.item.ItemStack icon;

      BlockCell(net.minecraft.world.level.block.Block block) {
         this.block = block;
         net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
         String path = id != null ? id.getPath() : "";
         String ns = id != null ? id.getNamespace() : "";
         this.search = (path + " " + ns + " " + BlockListSetting.displayName(block)).toLowerCase(Locale.ROOT);
      }

      public net.minecraft.world.item.ItemStack icon() {
         if (this.icon == null) {
            this.icon = new net.minecraft.world.item.ItemStack(this.block.asItem());
         }

         return this.icon;
      }

      public String label() {
         return BlockListSetting.displayName(this.block);
      }

      public boolean matches(String lowerQuery) {
         return this.search.contains(lowerQuery);
      }

      public boolean tracked() {
         return BlockGridModel.this.setting.find(this.block) != null;
      }

      public boolean enabled() {
         BlockListSetting.Target t = BlockGridModel.this.setting.find(this.block);
         return t != null && (Boolean)t.enabled.get();
      }

      public boolean selected() {
         return this.enabled();
      }

      public int color() {
         BlockListSetting.Target t = BlockGridModel.this.setting.find(this.block);
         return t != null ? (Integer)t.color.get() : BlockEspColors.smart(this.block);
      }

      public void toggle() {
         BlockListSetting.Target t = BlockGridModel.this.setting.find(this.block);
         if (t == null) {
            BlockGridModel.this.setting.add(this.block, true, BlockEspColors.smart(this.block));
         } else {
            t.enabled.toggle();
         }

      }

      public ColorSetting colorTarget() {
         BlockListSetting.Target t = BlockGridModel.this.setting.find(this.block);
         if (t == null) {
            t = BlockGridModel.this.setting.add(this.block, true, BlockEspColors.smart(this.block));
         }

         return t != null ? t.color : null;
      }
   }
}
