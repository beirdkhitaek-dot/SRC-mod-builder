package dev.ferroe.module.modules.donut;

import dev.ferroe.FerroeClient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongConsumer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;

public final class ServerLightCache {
   /** Bottom of the captured light band (covers amethyst generation range). */
   public static final int SCAN_Y_MIN = -60;
   public static final int SCAN_Y_MAX = 80;
   private static final boolean DEBUG_LOG = Boolean.getBoolean("ferroclient.sus.debug");
   private static final int TARGET_MIN_SECTION = net.minecraft.core.SectionPos.blockToSectionCoord(SCAN_Y_MIN);
   private static final int TARGET_MAX_SECTION = net.minecraft.core.SectionPos.blockToSectionCoord(SCAN_Y_MAX);
   /** Matches {@link SusChunkFinderModule.SusChunkScanner} geode band for deferral readiness. */
   private static final int GEODE_MIN_SECTION = net.minecraft.core.SectionPos.blockToSectionCoord(-58);
   private static final int GEODE_MAX_SECTION = net.minecraft.core.SectionPos.blockToSectionCoord(30);
   private static final ServerLightCache INSTANCE = new ServerLightCache();
   /** Amethyst stage luminance from block defaults: cluster, large, medium, small. */
   private static int[] stageLight;

   public static int[] stageLight() {
      int[] cached = stageLight;
      if (cached == null) {
         cached = new int[] {
               net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER.defaultBlockState().getLightEmission(),
               net.minecraft.world.level.block.Blocks.LARGE_AMETHYST_BUD.defaultBlockState().getLightEmission(),
               net.minecraft.world.level.block.Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState().getLightEmission(),
               net.minecraft.world.level.block.Blocks.SMALL_AMETHYST_BUD.defaultBlockState().getLightEmission()
         };
         stageLight = cached;
      }
      return cached;
   }

   /** Which growth stage emits this light level, or -1. */
   private static int stageForLight(int light) {
      if (light <= 0) {
         return -1;
      }
      int[] levels = stageLight();
      for (int i = 0; i < levels.length; ++i) {
         if (levels[i] == light) {
            return i;
         }
      }
      return -1;
   }

   private final ConcurrentHashMap sections = new ConcurrentHashMap();
   /** sectionKey -> per-stage counts, same index order as {@link #stageLight()}. */
   private final ConcurrentHashMap<Long, int[]> growthCounts = new ConcurrentHashMap<>();
   /** Sections whose nibbles have been walked. Raw data is kept for the rest. */
   private final Set<Long> analysed = ConcurrentHashMap.newKeySet();

   /** Walks sections held raw but not yet analysed (catch-up after enable). */
   public void analysePending() {
      for (Object raw : this.sections.entrySet()) {
         java.util.Map.Entry<?, ?> entry = (java.util.Map.Entry<?, ?>) raw;
         Long key = (Long) entry.getKey();
         if (this.analysed.add(key)) {
            this.cacheLight5(key, (byte[]) entry.getValue());
            this.markDirty(net.minecraft.core.SectionPos.x(key), net.minecraft.core.SectionPos.z(key));
         }
      }
   }
   private final ConcurrentHashMap light5Cells = new ConcurrentHashMap();
   private final Set dirtyChunks = ConcurrentHashMap.newKeySet();
   private final List<LongConsumer> dirtyListeners = new CopyOnWriteArrayList<>();

   private ServerLightCache() {
   }

   public static ServerLightCache get() {
      return INSTANCE;
   }

   public void clear() {
      this.sections.clear();
      this.light5Cells.clear();
      this.growthCounts.clear();
      this.analysed.clear();
      this.dirtyChunks.clear();
   }

   public boolean consumeDirty(int chunkX, int chunkZ) {
      return this.dirtyChunks.remove(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
   }

   public void addDirtyListener(LongConsumer listener) {
      this.dirtyListeners.add(listener);
   }

   public void markDirty(int chunkX, int chunkZ) {
      long key = net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ);
      this.dirtyChunks.add(key);

      for(LongConsumer listener : this.dirtyListeners) {
         listener.accept(key);
      }

   }

   public void ingest(int chunkX, int chunkZ, net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData data, net.minecraft.world.level.Level level, boolean analyse) {
      if (level != null) {
         int minLightSection = level.getMinSectionY() - 1;
         BitSet blockMask = data.getBlockYMask();
         BitSet emptyMask = data.getEmptyBlockYMask();
         List<byte[]> updates = data.getBlockUpdates();
         int updateIndex = 0;
         boolean changed = false;

         for(int i = blockMask.nextSetBit(0); i >= 0; i = blockMask.nextSetBit(i + 1)) {
            byte[] bytes = updateIndex < updates.size() ? (byte[])updates.get(updateIndex) : null;
            ++updateIndex;
            int sectionY = minLightSection + i;
            if (bytes != null && bytes.length == 2048 && sectionY >= TARGET_MIN_SECTION && sectionY <= TARGET_MAX_SECTION) {
               long sectionKey = net.minecraft.core.SectionPos.asLong(chunkX, sectionY, chunkZ);
               // Raw bytes always; the walk only when something is reading it.
               // Keeping the array is one clone, and it is the difference between
               // a chunk being recoverable later and being lost for the session.
               this.sections.put(sectionKey, bytes.clone());
               if (analyse) {
                  int light5Count = this.cacheLight5(sectionKey, bytes);
                  if (DEBUG_LOG && light5Count > 0) {
                     FerroeClient.LOGGER.info("[sus-light] section ({},{},{}): {} light-5 positions", new Object[]{chunkX, sectionY, chunkZ, light5Count});
                  }
                  this.analysed.add(sectionKey);
               }

               changed = true;
            }
         }

         for(int i = emptyMask.nextSetBit(0); i >= 0; i = emptyMask.nextSetBit(i + 1)) {
            int sectionY = minLightSection + i;
            if (sectionY >= TARGET_MIN_SECTION && sectionY <= TARGET_MAX_SECTION) {
               long sectionKey = net.minecraft.core.SectionPos.asLong(chunkX, sectionY, chunkZ);
               this.light5Cells.remove(sectionKey);
               this.growthCounts.remove(sectionKey);
               if (this.sections.remove(sectionKey) != null) {
                  changed = true;
               }
            }
         }

         if (changed) {
            this.markDirty(chunkX, chunkZ);
         }

      }
   }

   public int serverBlockLight(int x, int y, int z) {
      if (y >= SCAN_Y_MIN && y <= SCAN_Y_MAX) {
         byte[] data = (byte[])this.sections.get(net.minecraft.core.SectionPos.asLong(net.minecraft.core.SectionPos.blockToSectionCoord(x), net.minecraft.core.SectionPos.blockToSectionCoord(y), net.minecraft.core.SectionPos.blockToSectionCoord(z)));
         if (data == null) {
            return -1;
         } else {
            int index = (y & 15) << 8 | (z & 15) << 4 | x & 15;
            int b = data[index >> 1] & 255;
            return (index & 1) == 0 ? b & 15 : b >> 4 & 15;
         }
      } else {
         return -1;
      }
   }

   public boolean isServerLight5(int x, int y, int z) {
      return this.serverBlockLight(x, y, z) == 5;
   }

   /** One nibble pass: cluster positions plus per-stage growth counts. */
   private int cacheLight5(long sectionKey, byte[] nibbles) {
      short[] buffer = null;
      int count = 0;
      int[] stages = null;

      for(int index = 0; index < 4096; ++index) {
         int b = nibbles[index >> 1] & 255;
         int light = (index & 1) == 0 ? b & 15 : b >> 4 & 15;
         int stage = stageForLight(light);
         if (stage >= 0) {
            if (stages == null) {
               stages = new int[stageLight().length];
            }
            ++stages[stage];
         }
         if (stage == 0) {
            if (buffer == null) {
               buffer = new short[16];
            } else if (count == buffer.length) {
               buffer = Arrays.copyOf(buffer, buffer.length * 2);
            }

            buffer[count++] = (short)index;
         }
      }

      if (count == 0) {
         this.light5Cells.remove(sectionKey);
      } else {
         this.light5Cells.put(sectionKey, Arrays.copyOf(buffer, count));
      }
      if (stages == null) {
         this.growthCounts.remove(sectionKey);
      } else {
         this.growthCounts.put(sectionKey, stages);
      }

      return count;
   }

   /**
    * True when any server-light section for this chunk has been captured in the geode band.
    */
   public boolean hasChunkData(int chunkX, int chunkZ) {
      for (int sy = GEODE_MIN_SECTION; sy <= GEODE_MAX_SECTION; ++sy) {
         if (this.sections.containsKey(net.minecraft.core.SectionPos.asLong(chunkX, sy, chunkZ))) {
            return true;
         }
      }
      return false;
   }

   /**
    * Growth-stage histogram for a chunk, summed over the scanned Y band. Index
    * order matches {@link #stageLight()}: cluster, large, medium, small.
    */
   public int[] growthHistogram(int chunkX, int chunkZ) {
      int[] total = new int[stageLight().length];
      for (int sy = TARGET_MIN_SECTION; sy <= TARGET_MAX_SECTION; ++sy) {
         int[] stages = this.growthCounts.get(net.minecraft.core.SectionPos.asLong(chunkX, sy, chunkZ));
         if (stages != null) {
            for (int i = 0; i < total.length && i < stages.length; ++i) {
               total[i] += stages[i];
            }
         }
      }
      return total;
   }

   public List light5Positions(int chunkX, int chunkZ) {
      List<net.minecraft.core.BlockPos> out = null;
      int baseX = chunkX << 4;
      int baseZ = chunkZ << 4;

      for(int sy = TARGET_MIN_SECTION; sy <= TARGET_MAX_SECTION; ++sy) {
         short[] cells = (short[])this.light5Cells.get(net.minecraft.core.SectionPos.asLong(chunkX, sy, chunkZ));
         if (cells != null) {
            int baseY = sy << 4;

            for(short cell : cells) {
               int index = cell & '\uffff';
               int y = baseY + (index >> 8);
               if (y >= SCAN_Y_MIN && y <= SCAN_Y_MAX) {
                  if (out == null) {
                     out = new ArrayList<>();
                  }

                  out.add(new net.minecraft.core.BlockPos(baseX + (index & 15), y, baseZ + (index >> 4 & 15)));
               }
            }
         }
      }

      return out == null ? List.of() : out;
   }

   public void injectForTest(int x, int y, int z, int level) {
      int cx = net.minecraft.core.SectionPos.blockToSectionCoord(x);
      int cz = net.minecraft.core.SectionPos.blockToSectionCoord(z);
      long key = net.minecraft.core.SectionPos.asLong(cx, net.minecraft.core.SectionPos.blockToSectionCoord(y), cz);
      byte[] data = (byte[])this.sections.computeIfAbsent(key, (k) -> new byte[2048]);
      int index = (y & 15) << 8 | (z & 15) << 4 | x & 15;
      int bi = index >> 1;
      int shift = (index & 1) * 4;
      data[bi] = (byte)(data[bi] & ~(15 << shift) | (level & 15) << shift);
      this.cacheLight5(key, data);
      this.markDirty(cx, cz);
   }

   /** Radius kept while Sus Chunk Finder is off, so enabling it still has data. */
   public static final int IDLE_KEEP_RADIUS = 12;
   private static final int PRUNE_INTERVAL_TICKS = 100;
   private int pruneTick;

   /**
    * Bound the cache from the client tick. Sections are only ever added, so
    * without this a session accumulated every chunk it ever loaded — roughly
    * 14 KB per chunk, which reached hundreds of MB after enough travel.
    */
   public void tickPrune(int centerChunkX, int centerChunkZ, int radius) {
      if (++this.pruneTick < PRUNE_INTERVAL_TICKS) {
         return;
      }
      this.pruneTick = 0;
      this.pruneOutside(centerChunkX, centerChunkZ, radius);
   }

   /**
    * Drop cached light for chunks outside the given radius.
    */
   public void pruneOutside(int centerChunkX, int centerChunkZ, int radius) {
      java.util.function.Predicate<Object> outside = key -> {
         long sectionKey = (Long) key;
         int cx = net.minecraft.core.SectionPos.x(sectionKey);
         int cz = net.minecraft.core.SectionPos.z(sectionKey);
         return Math.abs(cx - centerChunkX) > radius || Math.abs(cz - centerChunkZ) > radius;
      };
      this.sections.keySet().removeIf(outside);
      this.light5Cells.keySet().removeIf(outside);
      this.analysed.removeIf(outside);
      this.growthCounts.keySet().removeIf(outside);
      this.dirtyChunks.removeIf(key -> {
         long chunkKey = (Long) key;
         return Math.abs(net.minecraft.world.level.ChunkPos.getX(chunkKey) - centerChunkX) > radius
               || Math.abs(net.minecraft.world.level.ChunkPos.getZ(chunkKey) - centerChunkZ) > radius;
      });
   }

   public boolean hasChunk(int chunkX, int chunkZ) {
      for(int sy = TARGET_MIN_SECTION; sy <= TARGET_MAX_SECTION; ++sy) {
         if (this.sections.containsKey(net.minecraft.core.SectionPos.asLong(chunkX, sy, chunkZ))) {
            return true;
         }
      }

      return false;
   }
}
