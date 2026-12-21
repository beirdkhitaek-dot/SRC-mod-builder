package dev.ferroe.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;

/**
 * Curates the block picker grid: placeable blocks only, no technical duplicates.
 */
public final class BlockPickerFilter {
   private static List<Block> cached;

   private static final Set<String> EXCLUDED_PATHS = Set.of(
         "piston_head",
         "moving_piston",
         "fire",
         "soul_fire",
         "water",
         "lava",
         "bubble_column",
         "nether_portal",
         "end_portal",
         "end_gateway",
         "redstone_wire",
         "tripwire",
         "cave_air",
         "void_air",
         "air",
         "structure_void",
         "light",
         "barrier"
   );

   private BlockPickerFilter() {
   }

   public static List<Block> pickableBlocks() {
      if (cached == null) {
         cached = build();
      }
      return cached;
   }

   private static List<Block> build() {
      Set<Item> seenItems = new HashSet<>();
      List<Block> out = new ArrayList<>();

      for (Block block : BuiltInRegistries.BLOCK) {
         if (!isPickable(block)) {
            continue;
         }
         Item item = block.asItem();
         if (!seenItems.add(item)) {
            continue;
         }
         out.add(block);
      }

      out.sort(Comparator.comparing(b -> BlockListSettingDisplay.name(b).toLowerCase(Locale.ROOT)));
      return List.copyOf(out);
   }

   private static boolean isPickable(Block block) {
      if (block == null || block == Blocks.AIR) {
         return false;
      }
      if (block.defaultBlockState().getRenderShape() == RenderShape.INVISIBLE) {
         return false;
      }
      Item item = block.asItem();
      if (!(item instanceof BlockItem) || item == Items.AIR) {
         return false;
      }
      Identifier id = BuiltInRegistries.BLOCK.getKey(block);
      if (id == null) {
         return false;
      }
      String path = id.getPath();
      if (EXCLUDED_PATHS.contains(path)) {
         return false;
      }
      // Attached / multi-part technical blocks without their own placement item.
      if (path.endsWith("_wall_head") || path.endsWith("_wall_skull")) {
         return false;
      }
      return true;
   }

   /** Avoid circular import with settings package. */
   public static final class BlockListSettingDisplay {
      private BlockListSettingDisplay() {
      }

      static String name(Block block) {
         try {
            return block.getName().getString();
         } catch (Throwable ignored) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            return id != null ? id.getPath() : "block";
         }
      }
   }
}
