package dev.ferroe.render;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.render.BlockEspModule;
import dev.ferroe.settings.BlockListSetting;
import dev.ferroe.util.BlockEspColors;
import dev.ferroe.util.EspBlockColors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Vector3fc;

public final class BlockEspRenderer {
   private static final int MAX_RESULTS = 1800;
   private static final int MAX_FILL = 140;
   private static final int MAX_OUTLINE = 420;
   /** Every drawn block gets a tracer when the setting is on. */
   private static final int MAX_TRACERS = Integer.MAX_VALUE;
   private static final double INSET = 0.002;
   private static final double FILL_DIST_BLOCKS = 56.0;
   private static final int IDLE_TICKS_BETWEEN_SWEEPS = 20;
   private static final IncrementalScan<Hit> SCAN = new IncrementalScan<>(6, 60_000, IDLE_TICKS_BETWEEN_SWEEPS);
   private static Set<Block> lastWanted = Set.of();
   private static final ArrayList<ScoredHit> SORTED = new ArrayList<>(512);

   private BlockEspRenderer() {
   }

   public static void clear() {
      SCAN.clear();
      lastWanted = Set.of();
      SORTED.clear();
   }

   public static void kick(BlockEspModule module) {
      Set<Block> wanted = wantedBlocks(module);
      if (wanted.isEmpty()) {
         SCAN.clear();
         lastWanted = Set.of();
         return;
      }
      lastWanted = wanted;
      int chunkRadius = renderChunkRadius();
      SCAN.kick(chunkRadius, chunkRadius, (chunk, out) -> scanChunk(chunk, wanted, out));
   }

   private static Set<Block> wantedBlocks(BlockEspModule module) {
      Set<Block> wanted = new HashSet<>();
      for (BlockListSetting.Target target : module.targets.targets()) {
         if ((Boolean) target.enabled.get() && target.block() != null) {
            wanted.add(target.block());
         }
      }
      return wanted;
   }

   private static int renderChunkRadius() {
      return Math.max(2, Minecraft.getInstance().options.renderDistance().get());
   }

   public static int cachedCount() {
      return SCAN.get().size();
   }

   public static void scan(BlockEspModule module) {
      Set<Block> wanted = wantedBlocks(module);
      if (wanted.isEmpty()) {
         SCAN.clear();
         lastWanted = Set.of();
      } else {
         if (!wanted.equals(lastWanted)) {
            lastWanted = wanted;
            SCAN.markDirty();
         }
         SCAN.tick(renderChunkRadius(), (chunk, out) -> scanChunk(chunk, wanted, out));
      }
   }

   private static int scanChunk(net.minecraft.world.level.chunk.LevelChunk chunk, Set<Block> wanted, List<Hit> out) {
      LevelChunkSection[] sections = chunk.getSections();
      int minSectionY = chunk.getMinSectionY();
      int baseX = chunk.getPos().getMinBlockX();
      int baseZ = chunk.getPos().getMinBlockZ();
      int blocks = 0;
      if (out.size() >= MAX_RESULTS) {
         return 0;
      }
      for (int s = 0; s < sections.length; ++s) {
         LevelChunkSection section = sections[s];
         if (!section.hasOnlyAir() && section.maybeHas(st -> wanted.contains(st.getBlock()))) {
            int baseY = (minSectionY + s) << 4;
            blocks += 4096;
            for (int y = 0; y < 16; ++y) {
               for (int z = 0; z < 16; ++z) {
                  for (int x = 0; x < 16; ++x) {
                     Block block = section.getBlockState(x, y, z).getBlock();
                     if (wanted.contains(block)) {
                        out.add(new Hit(baseX + x, baseY + y, baseZ + z, block));
                        if (out.size() >= MAX_RESULTS) {
                           return blocks;
                        }
                     }
                  }
               }
            }
         }
      }
      return blocks;
   }

   public static void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, Vec3 cam,
                             BlockEspModule module) {
      List<Hit> snapshot = SCAN.get();
      if (snapshot.isEmpty()) {
         return;
      }

      Map<Block, Integer> colorByBlock = new HashMap<>();
      for (BlockListSetting.Target target : module.targets.targets()) {
         if (target.block() != null) {
            colorByBlock.put(target.block(), (Integer) target.color.get());
         }
      }

      int fallback = BlockEspColors.readable((Integer) module.lineColor.get());
      int alpha = Math.clamp(module.highlightAlpha.getInt(), 0, 255);
      boolean drawTracers = module.tracers.get();
      int tracerAlpha = (Integer) module.tracerColor.get() >>> 24 & 255;
      if (tracerAlpha == 0) {
         tracerAlpha = 225;
      }
      ModuleManager modules = FerroeClient.modules();
      Vector3fc forward = Minecraft.getInstance().gameRenderer.getMainCamera().forwardVector();

      double maxDistSq = renderChunkRadius() * 16.0 * 0.92;
      maxDistSq = maxDistSq * maxDistSq;
      double fillDistSq = FILL_DIST_BLOCKS * FILL_DIST_BLOCKS;

      SORTED.clear();
      for (Hit hit : snapshot) {
         if (modules != null && modules.storageEsp != null && modules.storageEsp.coversBlock(hit.block())) {
            continue;
         }
         double cx = hit.x() + 0.5;
         double cy = hit.y() + 0.5;
         double cz = hit.z() + 0.5;
         double dx = cx - cam.x;
         double dy = cy - cam.y;
         double dz = cz - cam.z;
         double distSq = dx * dx + dy * dy + dz * dz;
         if (distSq > maxDistSq) {
            continue;
         }
         SORTED.add(new ScoredHit(hit, distSq));
      }

      if (SORTED.isEmpty()) {
         return;
      }

      SORTED.sort(Comparator.comparingDouble(h -> h.distSq));
      int total = SORTED.size();
      int fillLimit = total > 800 ? 50 : (total > 400 ? 80 : (total > 180 ? 110 : MAX_FILL));
      int outlineLimit = total > 800 ? 260 : (total > 400 ? 340 : MAX_OUTLINE);
      if (total > 180) {
         fillDistSq = 36.0 * 36.0;
      }
      if (total > 400) {
         fillDistSq = 24.0 * 24.0;
      }

      int rendered = 0;
      int tracers = 0;
      for (ScoredHit scored : SORTED) {
         if (rendered >= outlineLimit) {
            break;
         }
         Hit hit = scored.hit;
         double cx = hit.x() + 0.5;
         double cy = hit.y() + 0.5;
         double cz = hit.z() + 0.5;
         int raw;
         Integer preset = EspBlockColors.renderColor(hit.block());
         if (preset != null) {
            raw = preset;
         } else {
            raw = colorByBlock.getOrDefault(hit.block(), fallback);
         }
         int rgb = BlockEspColors.readable(raw) & 0xFFFFFF;
         int argb = rgb | alpha << 24;
         double x0 = hit.x() + INSET;
         double y0 = hit.y() + INSET;
         double z0 = hit.z() + INSET;
         double x1 = hit.x() + 1 - INSET;
         double y1 = hit.y() + 1 - INSET;
         double z1 = hit.z() + 1 - INSET;

         boolean withFill = rendered < fillLimit && scored.distSq <= fillDistSq;
         if (withFill) {
            EspBoxRenderer.storageBox(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, argb, 1.0F);
         } else {
            EspBoxRenderer.outline(bufferSource, poseStack, cam, x0, y0, z0, x1, y1, z1, argb, 1.0F);
         }
         ++rendered;

         if (drawTracers && tracers < MAX_TRACERS) {
            int col = rgb | tracerAlpha << 24;
            EspBoxRenderer.tracer(bufferSource, poseStack, cam, forward, cx, cy, cz, col, 1.15F);
            ++tracers;
         }
      }

      EspBoxRenderer.flush(bufferSource);
   }

   private record ScoredHit(Hit hit, double distSq) {
   }

   private static record Hit(int x, int y, int z, Block block) {
   }
}
