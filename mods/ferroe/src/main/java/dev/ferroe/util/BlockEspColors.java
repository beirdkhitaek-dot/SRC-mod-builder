package dev.ferroe.util;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Picks a readable ESP color from a block's map / material color. */
public final class BlockEspColors {
   private BlockEspColors() {
   }

   /** Opaque ARGB suitable for ESP outlines/fills. Never pure black. */
   public static int smart(Block block) {
      if (block == null) {
         return Colors.FERROE_ACCENT;
      }
      Integer preset = EspBlockColors.forBlock(block);
      if (preset != null) {
         return preset;
      }
      try {
         BlockState state = block.defaultBlockState();
         MapColor map = state.getMapColor(null, null);
         if (map == null || map == MapColor.NONE) {
            return fallbackFromName(block);
         }
         return readable(map.col | 0xFF000000);
      } catch (Throwable t) {
         return fallbackFromName(block);
      }
   }

   /** Lift near-black / muddy colors so ESP stays visible through walls. */
   public static int readable(int argb) {
      int r = Colors.red(argb);
      int g = Colors.green(argb);
      int b = Colors.blue(argb);
      float lum = 0.2126F * r + 0.7152F * g + 0.0722F * b;
      if (lum < 28.0F) {
         return Colors.rgb(72, 78, 98);
      }
      if (lum < 95.0F) {
         float lift = (95.0F - lum) / 95.0F;
         r = Math.min(255, Math.round(r + (118 - r) * lift * 0.82F));
         g = Math.min(255, Math.round(g + (128 - g) * lift * 0.82F));
         b = Math.min(255, Math.round(b + (148 - b) * lift * 0.82F));
         return Colors.rgb(r, g, b);
      }
      if (lum > 230.0F) {
         return Colors.rgb(Math.max(160, r - 40), Math.max(160, g - 40), Math.max(170, b - 30));
      }
      return Colors.rgb(r, g, b);
   }

   private static int fallbackFromName(Block block) {
      Integer preset = EspBlockColors.forBlock(block);
      if (preset != null) {
         return preset;
      }
      String path = "";
      try {
         path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
      } catch (Throwable ignored) {
      }
      if (path.contains("diamond")) return Colors.rgb(80, 220, 230);
      if (path.contains("emerald")) return Colors.rgb(40, 200, 100);
      if (path.contains("gold") || path.contains("raw_gold")) return Colors.rgb(240, 200, 50);
      if (path.contains("iron") || path.contains("raw_iron")) return Colors.rgb(200, 180, 160);
      if (path.contains("copper")) return Colors.rgb(220, 120, 70);
      if (path.contains("coal") || path.contains("black")) return Colors.rgb(72, 78, 98);
      if (path.contains("lapis")) return Colors.rgb(50, 90, 200);
      if (path.contains("redstone")) return Colors.rgb(220, 40, 40);
      if (path.contains("ancient_debris") || path.contains("netherite")) return Colors.rgb(110, 70, 60);
      if (path.contains("amethyst")) return Colors.rgb(210, 155, 255);
      if (path.contains("quartz")) return Colors.rgb(220, 210, 200);
      if (path.contains("grass") || path.contains("fern") || path.contains("leaf")) return Colors.rgb(95, 175, 85);
      return Colors.FERROE_ACCENT;
   }
}
