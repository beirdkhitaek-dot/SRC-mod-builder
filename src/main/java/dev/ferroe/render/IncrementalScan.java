package dev.ferroe.render;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * Near-first chunk sweep. Publishes a complete hit list each finished pass.
 * Callers should use a high chunks/budget so a full radius finishes in one tick
 * (instant ESP — no staggered reveal).
 */
public final class IncrementalScan<T> {
   private final int chunksPerTick;
   private final int blockBudgetPerTick;
   private final int idleTicks;
   private volatile List<T> published = List.of();
   private List<T> building = new ArrayList<>();
   private int cursor;
   private int[] order = new int[0];
   private int orderRadius = -1;
   private int sweepPcx = Integer.MIN_VALUE;
   private int sweepPcz = Integer.MIN_VALUE;
   private int cooldown;
   private boolean dirty;

   public IncrementalScan(int chunksPerTick, int blockBudgetPerTick, int idleTicks) {
      this.chunksPerTick = chunksPerTick;
      this.blockBudgetPerTick = blockBudgetPerTick;
      this.idleTicks = idleTicks;
   }

   public List<T> get() {
      return this.published;
   }

   public void markDirty() {
      this.dirty = true;
      this.cooldown = 0;
   }

   public void clear() {
      this.published = List.of();
      this.building = new ArrayList<>();
      this.cursor = 0;
      this.cooldown = 0;
      this.dirty = false;
      this.sweepPcx = this.sweepPcz = Integer.MIN_VALUE;
   }

   /**
    * Immediately scan the nearest {@code nearRadius} ring and publish, then continue
    * a full dirty sweep on subsequent ticks. Call from module {@code onEnable}.
    */
   public void kick(int fullRadius, int nearRadius, ChunkScanner<T> scanner) {
      this.markDirty();
      this.ensureOrder(fullRadius);
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         return;
      }
      BlockPos origin = EspCamera.blockPos(mc);
      int pcx = origin.getX() >> 4;
      int pcz = origin.getZ() >> 4;
      int near = Math.max(1, Math.min(nearRadius, fullRadius));
      int nearSq = near * near;
      List<T> nearHits = new ArrayList<>();
      for (int packed : this.order) {
         int dx = (short) (packed >> 16);
         int dz = (short) (packed & 0xFFFF);
         if (dx * dx + dz * dz > nearSq) {
            break;
         }
         scanner.scan(level.getChunk(pcx + dx, pcz + dz), nearHits);
      }
      this.published = List.copyOf(nearHits);
      this.sweepPcx = pcx;
      this.sweepPcz = pcz;
      this.building = new ArrayList<>(nearHits);
      this.cursor = 0;
      for (int packed : this.order) {
         int dx = (short) (packed >> 16);
         int dz = (short) (packed & 0xFFFF);
         if (dx * dx + dz * dz > nearSq) {
            break;
         }
         this.cursor++;
      }
      this.dirty = false;
      this.cooldown = 0;
   }

   public void tick(int radius, ChunkScanner<T> scanner) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         return;
      }
      BlockPos origin = EspCamera.blockPos(mc);
      int pcx = origin.getX() >> 4;
      int pcz = origin.getZ() >> 4;
      if (this.orderRadius != radius) {
         this.ensureOrder(radius);
         this.dirty = true;
      }
      if (pcx != this.sweepPcx || pcz != this.sweepPcz) {
         this.dirty = true;
         this.cooldown = 0;
      }

      if (this.cursor == 0) {
         if (!this.dirty && this.cooldown > 0) {
            --this.cooldown;
            return;
         }
         this.sweepPcx = pcx;
         this.sweepPcz = pcz;
         this.building = new ArrayList<>();
         this.dirty = false;
         // Keep previous published until this sweep finishes — no shrink-flicker.
      }
      // A sweep in progress is never restarted. It used to be: crossing a chunk
      // border set dirty, which threw the partial sweep away and began again
      // from the centre. While flying you cross a border faster than a sweep
      // finishes, so it never reached the end, never published, and the ESP sat
      // on whatever it last had — which is why toggling the module off and on
      // was the only way to make it show anything. Movement is still recorded;
      // it is acted on once the current pass completes.

      int total = this.order.length;
      int chunks = 0;
      for (int blocks = 0; this.cursor < total && chunks < this.chunksPerTick && blocks < this.blockBudgetPerTick; ++chunks) {
         int packed = this.order[this.cursor];
         int dx = (short) (packed >> 16);
         int dz = (short) (packed & 0xFFFF);
         blocks += scanner.scan(level.getChunk(this.sweepPcx + dx, this.sweepPcz + dz), this.building);
         ++this.cursor;
      }

      if (this.cursor >= total) {
         this.published = List.copyOf(this.building);
         this.building = new ArrayList<>();
         this.cursor = 0;
         // Drifted while sweeping, or something asked for a refresh? Start the
         // next pass straight away rather than idling on a stale result.
         boolean moved = pcx != this.sweepPcx || pcz != this.sweepPcz;
         this.cooldown = (moved || this.dirty) ? 0 : this.idleTicks;
      }
   }

   private void ensureOrder(int radius) {
      if (this.orderRadius != radius) {
         int side = 2 * radius + 1;
         Integer[] offs = new Integer[side * side];
         int i = 0;
         for (int dx = -radius; dx <= radius; ++dx) {
            for (int dz = -radius; dz <= radius; ++dz) {
               offs[i++] = (dx & 0xFFFF) << 16 | dz & 0xFFFF;
            }
         }
         Arrays.sort(offs, (a, b) -> {
            int adx = (short) (a >> 16);
            int adz = (short) (a & 0xFFFF);
            int bdx = (short) (b >> 16);
            int bdz = (short) (b & 0xFFFF);
            return Integer.compare(adx * adx + adz * adz, bdx * bdx + bdz * bdz);
         });
         int[] out = new int[offs.length];
         for (int k = 0; k < offs.length; ++k) {
            out[k] = offs[k];
         }
         this.order = out;
         this.orderRadius = radius;
      }
   }

   public interface ChunkScanner<T> {
      int scan(net.minecraft.world.level.chunk.LevelChunk chunk, List<T> building);
   }
}
