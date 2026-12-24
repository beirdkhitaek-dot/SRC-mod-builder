package com.petey.addon.modules;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.LoggerFactory;

final class TunnelActivityEstimator {
   private final ExecutorService executor = Executors.newSingleThreadExecutor(TunnelActivityEstimator::newDaemonThread);
   private volatile CaveGenEngine caveGenEngine;
   private volatile boolean measuring;
   private volatile double[] latestResult;

   void measureAroundAsync(ClientWorld var1, BlockPos var2) {
      if (!this.measuring && var1 != null) {
         HashMap<Long, WorldChunk> var3 = new HashMap<>();
         ChunkPos var4 = new ChunkPos(var2);

         for (int var5 = -4; var5 <= 4; var5++) {
            for (int var6 = -4; var6 <= 4; var6++) {
               WorldChunk var7 = var1.getChunkManager().getWorldChunk(var4.x + var5, var4.z + var6, false);
               if (var7 != null) {
                  var3.put(ChunkPos.toLong(var4.x + var5, var4.z + var6), var7);
               }
            }
         }

         if (!var3.isEmpty()) {
            this.measuring = true;
            this.executor.submit(() -> this.computeActivityRatio(var1, var3));
         }
      }
   }

   double[] pollResult() {
      double[] var1 = this.latestResult;
      this.latestResult = null;
      return var1;
   }

   private void computeActivityRatio(ClientWorld var1, Map<Long, WorldChunk> var2) {
      try {
         CaveGenEngine var3 = this.caveGenEngine;
         if (var3 == null) {
            this.caveGenEngine = var3 = new CaveGenEngine(6608149111735331168L, var1.getRegistryManager(), var1.getBottomY(), var1.getHeight());
         }

         long var4 = 0L;
         long var6 = 0L;
         Mutable var8 = new Mutable();

         for (Entry var10 : var2.entrySet()) {
            int var11 = ChunkPos.getPackedX((Long)var10.getKey());
            int var12 = ChunkPos.getPackedZ((Long)var10.getKey());
            byte[] var13 = var3.generate(var11, var12, -64, -30);

            for (int var14 = 0; var14 < var13.length; var14++) {
               if (var13[var14] == 0) {
                  var4++;
                  BlockState var15 = ((WorldChunk)var10.getValue())
                     .getBlockState(var8.set((var11 << 4) + (var14 & 15), (var14 >> 8) + -64, (var12 << 4) + (var14 >> 4 & 15)));
                  if (var15.isAir() || !var15.getFluidState().isEmpty()) {
                     var6++;
                  }
               }
            }
         }

         this.latestResult = new double[]{var4 == 0L ? 0.0 : (double)var6 / var4, var2.size()};
      } catch (Throwable var19) {
         LoggerFactory.getLogger("Petey").warn("[TunnelFly] activity measure failed", var19);
      } finally {
         this.measuring = false;
      }
   }

   private static Thread newDaemonThread(Runnable var0) {
      Thread var1 = new Thread(var0, "Petey TunnelFly activity");
      var1.setDaemon(true);
      var1.setPriority(1);
      return var1;
   }
}
