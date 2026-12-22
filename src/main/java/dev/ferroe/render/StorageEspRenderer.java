package dev.ferroe.render;

import java.util.ArrayList;
import java.util.List;

import dev.ferroe.module.modules.render.StorageEspModule;
import dev.ferroe.util.Colors;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.BarrelBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

public final class StorageEspRenderer {
   private static final int INTERACTED_RGB = 6579300;

   private StorageEspRenderer() {
   }

   private static final long SWEEP_NANOS = 500_000_000L;
   private static long lastSweepNs;
   private static int lastCx = Integer.MIN_VALUE;
   private static int lastCz = Integer.MIN_VALUE;
   private static Object lastLevel;
   private static List<long[]> cachedPos = new ArrayList<>();
   private static List<StorageEspModule.StorageType> cachedTypes = new ArrayList<>();

   private static void drawOne(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                               StorageEspModule module, ClientLevel level, BlockPos pos,
                               StorageEspModule.StorageType type, int alphaBits, boolean drawTracers, boolean hideOpened) {
      if (hideOpened && module.isInteracted(pos.getX(), pos.getY(), pos.getZ())) {
         return;
      }
      int rgb = module.isInteracted(pos.getX(), pos.getY(), pos.getZ())
            ? INTERACTED_RGB
            : resolveRgb(module, level, pos, type);
      EspBoxRenderer.solidBox(bufferSource, poseStack, cam, pos.getX(), pos.getY(), pos.getZ(), alphaBits | rgb);
      if (drawTracers) {
         ScreenTracerRenderer.queue(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, Colors.withAlpha(rgb, 0.85F));
      }
   }


   /** Nothing is cached any more, so there is nothing to clear. */
   public static void clear() {
      cachedPos = new ArrayList<>();
      cachedTypes = new ArrayList<>();
      lastSweepNs = 0L;
   }

   /** Full view distance — matches client render distance (chunks × 16). */
   public static int renderDistanceChunks() {
      return Math.max(2, Minecraft.getInstance().options.renderDistance().get());
   }

   public static double renderDistanceBlocks() {
      return renderDistanceChunks() * 16.0;
   }

   /** Force a full-range scan so ESP shows immediately when the module is toggled on. */





   public static void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                             StorageEspModule module) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null || mc.player == null) {
         return;
      }
      int alphaBits = Math.clamp(module.highlightAlpha.getInt(), 0, 255) << 24;
      boolean drawTracers = module.tracers.get();
      boolean hideOpened = module.hideOpened();
      // Bound storage ESP purely by loaded-chunk radius — no extra distance cap.
      // range — view distance plus three, with no per-block distance test. The
      // extra radius check we had clipped the corners of that square for no
      // reason and behaved like a hidden range setting.
      // The block-entity sweep over every loaded chunk used to run EVERY FRAME (hundreds of chunks).
      // It now runs about twice a second and the frame just draws the cached list.
      long nowNs = System.nanoTime();
      int radius = renderDistanceChunks() + 3;
      int centreX = mc.player.chunkPosition().x;
      int centreZ = mc.player.chunkPosition().z;
      if (nowNs - lastSweepNs > SWEEP_NANOS || centreX != lastCx || centreZ != lastCz || level != lastLevel) {
         lastSweepNs = nowNs;
         lastCx = centreX;
         lastCz = centreZ;
         lastLevel = level;
         List<long[]> found = new ArrayList<>();
         List<StorageEspModule.StorageType> foundTypes = new ArrayList<>();
         for (int cx = centreX - radius; cx <= centreX + radius; ++cx) {
            for (int cz = centreZ - radius; cz <= centreZ + radius; ++cz) {
               LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
               if (chunk == null) {
                  continue;
               }
               for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                  StorageEspModule.StorageType type = classify(level.getBlockState(pos).getBlock());
                  if (type == null || isPistonType(type)) {
                     continue;
                  }
                  found.add(new long[]{pos.asLong()});
                  foundTypes.add(type);
               }
            }
         }
         cachedPos = found;
         cachedTypes = foundTypes;
      }

      BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
      List<long[]> cp = cachedPos;
      List<StorageEspModule.StorageType> ct = cachedTypes;
      for (int i = 0; i < cp.size(); i++) {
         StorageEspModule.StorageType type = ct.get(i);
         if (!module.isTypeEnabled(type)) {
            continue;
         }
         mp.set(cp.get(i)[0]);
         drawOne(bufferSource, poseStack, cam, module, level, mp, type, alphaBits, drawTracers, hideOpened);
      }
      // Pistons: only the ones the server just moved (a handful), looked up from the flash tracker.
      PistonFlashTracker.forEachActive(key -> {
         mp.set(key);
         StorageEspModule.StorageType type = classify(level.getBlockState(mp).getBlock());
         if (type == null || !isPistonType(type) || !module.isTypeEnabled(type)) {
            return;
         }
         if (PistonFlashTracker.flash(mp.getX(), mp.getY(), mp.getZ()) <= 0.0F) {
            return;
         }
         drawOne(bufferSource, poseStack, cam, module, level, mp, type, alphaBits, drawTracers, hideOpened);
      });
      EspBoxRenderer.flush(bufferSource);
   }


   private static boolean isPistonType(StorageEspModule.StorageType type) {
      return type == StorageEspModule.StorageType.PISTON
            || type == StorageEspModule.StorageType.STICKY_PISTON;
   }




   private static boolean isStorage(net.minecraft.world.level.block.state.BlockState state) {
      return classify(state.getBlock()) != null;
   }

   private static StorageEspModule.StorageType classify(net.minecraft.world.level.block.Block b) {
      return classifyPublic(b);
   }

   public static StorageEspModule.StorageType classifyPublic(net.minecraft.world.level.block.Block b) {
      if (b instanceof net.minecraft.world.level.block.TrappedChestBlock) {
         return StorageEspModule.StorageType.TRAPPED;
      } else if (b instanceof net.minecraft.world.level.block.ChestBlock) {
         return StorageEspModule.StorageType.CHEST;
      } else if (b instanceof net.minecraft.world.level.block.EnderChestBlock) {
         return StorageEspModule.StorageType.ENDER;
      } else if (b instanceof net.minecraft.world.level.block.ShulkerBoxBlock) {
         return StorageEspModule.StorageType.SHULKER;
      } else if (b instanceof net.minecraft.world.level.block.BarrelBlock) {
         return StorageEspModule.StorageType.BARREL;
      } else if (b instanceof net.minecraft.world.level.block.SpawnerBlock) {
         return StorageEspModule.StorageType.SPAWNER;
      } else if (b instanceof net.minecraft.world.level.block.HopperBlock) {
         return StorageEspModule.StorageType.HOPPER;
      } else if (b == net.minecraft.world.level.block.Blocks.STICKY_PISTON) {
         return StorageEspModule.StorageType.STICKY_PISTON;
      } else if (b == net.minecraft.world.level.block.Blocks.PISTON) {
         return StorageEspModule.StorageType.PISTON;
      } else if (b instanceof net.minecraft.world.level.block.DropperBlock) {
         return StorageEspModule.StorageType.DROPPER;
      } else if (b instanceof net.minecraft.world.level.block.DispenserBlock) {
         return StorageEspModule.StorageType.DISPENSER;
      } else if (b instanceof net.minecraft.world.level.block.AbstractFurnaceBlock) {
         return StorageEspModule.StorageType.FURNACE;
      } else if (b instanceof net.minecraft.world.level.block.BrewingStandBlock) {
         return StorageEspModule.StorageType.FURNACE;
      } else {
         return null;
      }
   }

   private static int resolveRgb(StorageEspModule module, ClientLevel level, BlockPos pos, StorageEspModule.StorageType type) {
      int base = module.canonicalColorFor(type) & 0xFFFFFF;
      if (type != StorageEspModule.StorageType.SHULKER || !module.coloredShulkers.get()) {
         return base;
      }
      Block block = level.getBlockState(pos).getBlock();
      if (!(block instanceof ShulkerBoxBlock shulker)) {
         return base;
      }
      net.minecraft.world.item.DyeColor dye = shulker.getColor();
      if (dye == null) {
         return base; // undyed — list color (lighter purple)
      }
      return dyeEspColor(dye);
   }

   /**
    * Vanilla-ish shulker dye tints. Blue is intentionally darker than spawner (#1E90FF)
    * so the two never read as the same color.
    */
   private static int dyeEspColor(net.minecraft.world.item.DyeColor dye) {
      return switch (dye) {
         case WHITE -> 0xF9FFFE;
         case ORANGE -> 0xF9801D;
         case MAGENTA -> 0xC74EBD;
         case LIGHT_BLUE -> 0x3AB3DA;
         case YELLOW -> 0xFED83D;
         case LIME -> 0x80C71F;
         case PINK -> 0xF38BAA;
         case GRAY -> 0x474F52;
         case LIGHT_GRAY -> 0x9D9D97;
         case CYAN -> 0x169C9C;
         case PURPLE -> 0x8932B8;
         case BLUE -> 0x3C44AA; // distinct from spawner dodger-blue
         case BROWN -> 0x835432;
         case GREEN -> 0x5E7C16;
         case RED -> 0xB02E26;
         case BLACK -> 0x1D1D21;
      };
   }
}
