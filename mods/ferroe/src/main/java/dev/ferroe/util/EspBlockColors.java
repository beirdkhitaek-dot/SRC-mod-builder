package dev.ferroe.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;

/** Shared highlight colours for storage blocks — Storage ESP and Block ESP. */
public final class EspBlockColors {
   /** Bump when preset colours change — triggers a one-time config reset. */
   public static final int PALETTE_VERSION = 2;

   public static final int CHEST = 0xFF9C5B00;
   public static final int TRAPPED = 0xFFC85B00;
   public static final int ENDER = 0xFF7500FF;
   public static final int SHULKER = 0xFF86009E;
   public static final int BARREL = 0xFFFF8C8C;
   public static final int SPAWNER = 0xFF3FB894;
   public static final int PISTON = 0xFF23E200;
   public static final int DISPENSER = 0xFF707070;
   public static final int DROPPER = 0xFF909090;
   public static final int HOPPER = 0xFF228838;
   public static final int FURNACE = 0xFF7D7D7D;

   private EspBlockColors() {
   }

   /** Canonical RGB for a storage block, or null when this module has no preset. */
   public static Integer forBlock(Block block) {
      if (block == null) {
         return null;
      }
      if (block instanceof TrappedChestBlock) {
         return TRAPPED;
      }
      if (block instanceof ChestBlock) {
         return CHEST;
      }
      if (block instanceof EnderChestBlock) {
         return ENDER;
      }
      if (block instanceof ShulkerBoxBlock) {
         return SHULKER;
      }
      if (block instanceof BarrelBlock) {
         return BARREL;
      }
      if (block instanceof SpawnerBlock) {
         return SPAWNER;
      }
      if (block instanceof PistonBaseBlock) {
         return PISTON;
      }
      if (block instanceof HopperBlock) {
         return HOPPER;
      }
      if (block instanceof AbstractFurnaceBlock) {
         return FURNACE;
      }
      if (block instanceof DispenserBlock) {
         String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
         return path.contains("dropper") ? DROPPER : DISPENSER;
      }
      return null;
   }

   /** Storage ESP container key → canonical colour, or {@code -1} when unknown. */
   public static int colorForKey(String key) {
      if (key == null) {
         return -1;
      }
      return switch (key) {
         case "chest" -> CHEST;
         case "trapped" -> TRAPPED;
         case "ender" -> ENDER;
         case "shulker" -> SHULKER;
         case "barrel" -> BARREL;
         case "spawner" -> SPAWNER;
         case "piston", "sticky_piston" -> PISTON;
         case "dispenser" -> DISPENSER;
         case "dropper" -> DROPPER;
         case "hopper" -> HOPPER;
         case "furnace" -> FURNACE;
         default -> -1;
      };
   }

   /** Canonical preset colour for rendering, or {@code null} to use saved/custom. */
   public static Integer renderColor(Block block) {
      return forBlock(block);
   }

   public static Integer renderColor(String storageKey) {
      int rgb = colorForKey(storageKey);
      return rgb >= 0 ? rgb : null;
   }
   public static boolean isLegacyDefault(int argb) {
      int rgb = argb | 0xFF000000;
      return rgb == 0xFFCC7722 || rgb == 0xFFDC4444 || rgb == 0xFF9040E8 || rgb == 0xFF9868B8
            || rgb == 0xFFC89868 || rgb == 0xFF3080D8 || rgb == 0xFF45C868 || rgb == 0xFF38A050
            || rgb == 0xFF888480 || rgb == 0xFF757575 || rgb == 0xFF909090
            || rgb == 0xFF0C3D6E || rgb == 0xFFCC7018 || rgb == 0xFFB01818 || rgb == 0xFF3D1060
            || rgb == 0xFF9A5CB8 || rgb == 0xFFA08050 || rgb == 0xFF32CD32 || rgb == 0xFF6E6964
            || rgb == 0x1565A0
            || argb == -22016 || argb == -8912641 || argb == -7842560 || argb == -16711936
            || argb == -7829368 || argb == -7566196;
   }

   public static int resolve(Block block, int savedRgb) {
      Integer canonical = forBlock(block);
      if (canonical == null) {
         return savedRgb;
      }
      if (isLegacyDefault(savedRgb)) {
         return canonical;
      }
      return savedRgb;
   }
}
