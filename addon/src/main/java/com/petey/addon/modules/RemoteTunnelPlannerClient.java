package com.petey.addon.modules;

import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

final class RemoteTunnelPlannerClient {
   private static final byte FLAG_SOLID = 1;
   private static final byte FLAG_FLUID = 2;
   private static final byte FLAG_LAVA = 4;
   private static final byte FLAG_UNBREAKABLE = 8;
   private static final byte FLAG_HAZARD = 16;
   private static final byte FLAG_UNLOADED = -128;

   private static final int[] DX = new int[]{1, -1, 0, 0};
   private static final int[] DZ = new int[]{0, 0, 1, -1};
   private static final int[] PERP_X = new int[]{0, 0, 1, 1};
   private static final int[] PERP_Z = new int[]{1, 1, 0, 0};
   private static final int MAX_PATH_STEPS = 80;

   // Tick-based move costs matching server planner
   private static final double COST_WALK_TICKS = 4.0;
   private static final double COST_CLIMB_TICKS = 8.0;
   private static final double COST_DIG_TICKS = 10.0;
   private static final double COST_SHAFT_TICKS = 12.0;
   private static final double COST_TURN_TICKS = 2.0;

   static int lastPlannedNodeCount;
   static long lastPlanDurationMs;
   private static final Reference2ByteOpenHashMap<BlockState> blockFlagsCache = new Reference2ByteOpenHashMap<>();

   static {
      blockFlagsCache.defaultReturnValue((byte)-1);
   }

   private RemoteTunnelPlannerClient() {
   }

   static boolean isPlannerUnavailable() {
      return false;
   }

   static PathSolveResult requestPlan(
      ClientWorld world,
      int startX,
      int startY,
      int startZ,
      boolean axisIsX,
      int coord,
      int targetY,
      int lo,
      int hi,
      Direction facing,
      int horizRadius,
      int vertRadius,
      int maxNodes,
      LongSet blockedCells
   ) {
      long startNanos = System.nanoTime();
      lastPlannedNodeCount = 0;

      if (world == null) {
         lastPlanDurationMs = 0L;
         return new PathSolveResult(null, true);
      }

      int originX = startX - horizRadius - 2;
      int originZ = startZ - horizRadius - 2;
      int originY = startY - vertRadius - 8;
      int sizeX = 2 * (horizRadius + 2) + 1;
      int sizeZ = sizeX;
      int sizeY = 2 * vertRadius + 8 + 4 + 1;

      byte[] grid = new byte[sizeX * sizeY * sizeZ];
      fillVoxelGrid(world, grid, originX, originY, originZ, sizeX, sizeY, sizeZ);

      List<PlannerMove> moves = solveLocalAStar(
         grid, originX, originY, originZ, sizeX, sizeY, sizeZ,
         startX, startY, startZ, axisIsX, coord, targetY, lo, hi,
         facing, maxNodes, blockedCells
      );

      lastPlanDurationMs = (System.nanoTime() - startNanos) / 1_000_000L;
      return new PathSolveResult(moves, true);
   }

   private static List<PlannerMove> solveLocalAStar(
      byte[] grid,
      int originX,
      int originY,
      int originZ,
      int sizeX,
      int sizeY,
      int sizeZ,
      int startX,
      int startY,
      int startZ,
      boolean axisIsX,
      int coord,
      int targetY,
      int lo,
      int hi,
      Direction facing,
      int maxNodes,
      LongSet blockedCells
   ) {
      int sx = startX - originX;
      int sy = startY - originY;
      int sz = startZ - originZ;
      if (!inBounds(sx, sy, sz, sizeX, sizeY, sizeZ)) {
         return null;
      }

      int totalCells = sizeX * sizeY * sizeZ;
      double[] gScore = new double[totalCells];
      Arrays.fill(gScore, Double.POSITIVE_INFINITY);
      int[] parent = new int[totalCells];
      Arrays.fill(parent, -1);
      byte[] moveFlags = new byte[totalCells]; // bit 0 = shaft, bits 1..3 = dir + 1
      boolean[] closed = new boolean[totalCells];

      int startIdx = idx(sx, sy, sz, sizeY, sizeZ);
      gScore[startIdx] = 0.0;
      int initDir = dirIndex(facing);
      moveFlags[startIdx] = (byte)((initDir + 1) << 1);

      MinHeap heap = new MinHeap(1024);
      heap.push(startIdx, heuristic(startX, startY, startZ, axisIsX, coord, targetY, lo, hi));

      int expanded = 0;
      int goalIdx = -1;

      while (!heap.isEmpty() && expanded < maxNodes) {
         int curIdx = heap.pop();
         if (closed[curIdx]) {
            continue;
         }
         closed[curIdx] = true;
         expanded++;

         int cx = curIdx / (sizeY * sizeZ);
         int rem = curIdx % (sizeY * sizeZ);
         int cy = rem / sizeZ;
         int cz = rem % sizeZ;

         int wx = originX + cx;
         int wy = originY + cy;
         int wz = originZ + cz;

         if (isGoal(wx, wy, wz, axisIsX, coord, targetY, lo, hi)) {
            goalIdx = curIdx;
            break;
         }

         double curG = gScore[curIdx];
         int prevDir = ((moveFlags[curIdx] >> 1) & 7) - 1;

         // 1. Horizontal & step (+/-1 Y) moves in 4 cardinal directions
         for (int d = 0; d < 4; d++) {
            int nx = cx + DX[d];
            int nz = cz + DZ[d];
            if (nx < 1 || nx >= sizeX - 1 || nz < 1 || nz >= sizeZ - 1) {
               continue;
            }

            for (int dy = -1; dy <= 1; dy++) {
               int ny = cy + dy;
               if (ny < 2 || ny >= sizeY - 3) {
                  continue;
               }
               if (dy > 0 && !isHeadClear(grid, cx, cy + 2, cz, sizeY, sizeZ)) {
                  continue;
               }

               int nwx = originX + nx;
               int nwy = originY + ny;
               int nwz = originZ + nz;
               if (blockedCells != null && blockedCells.contains(BlockPos.asLong(nwx, nwy, nwz))) {
                  continue;
               }

               if (!hasFloorSupport(grid, nx, ny, nz, sizeY, sizeZ)) {
                  continue;
               }
               int slabSolidCount = inspectDrillSlab(grid, nx, ny, nz, d, sizeX, sizeY, sizeZ);
               if (slabSolidCount < 0) {
                  continue;
               }

               int nextIdx = idx(nx, ny, nz, sizeY, sizeZ);
               if (closed[nextIdx]) {
                  continue;
               }

               double stepCost = (dy != 0) ? COST_CLIMB_TICKS : COST_WALK_TICKS;
               if (slabSolidCount > 0) {
                  stepCost += COST_DIG_TICKS + (slabSolidCount - 1) * 1.0;
               }
               if (prevDir >= 0 && prevDir != d) {
                  stepCost += COST_TURN_TICKS;
               }

               double tentativeG = curG + stepCost;
               if (tentativeG < gScore[nextIdx]) {
                  gScore[nextIdx] = tentativeG;
                  parent[nextIdx] = curIdx;
                  moveFlags[nextIdx] = (byte)(((d + 1) << 1));
                  double f = tentativeG + heuristic(nwx, nwy, nwz, axisIsX, coord, targetY, lo, hi);
                  heap.push(nextIdx, f);
               }
            }
         }

         // 2. Vertical shaft drops directly downward (when above targetY)
         if (wy > targetY) {
            int targetDropY = targetY - originY;
            int minDropY = Math.max(2, targetDropY);
            for (int ny = cy - 2; ny >= minDropY; ny--) {
               int nwy = originY + ny;
               if (blockedCells != null && blockedCells.contains(BlockPos.asLong(wx, nwy, wz))) {
                  break;
               }
               int shaftSolidBlocks = inspectShaft(grid, cx, ny, cz, cy, sizeX, sizeY, sizeZ);
               if (shaftSolidBlocks < 0) {
                  break;
               }
               if (!isSolidFloor(grid, cx, ny - 1, cz, sizeY, sizeZ)) {
                  continue;
               }

               int nextIdx = idx(cx, ny, cz, sizeY, sizeZ);
               if (closed[nextIdx]) {
                  continue;
               }

               int dropDist = cy - ny;
               double stepCost = COST_SHAFT_TICKS + dropDist * COST_WALK_TICKS + shaftSolidBlocks * (COST_DIG_TICKS * 0.5);
               double tentativeG = curG + stepCost;
               if (tentativeG < gScore[nextIdx]) {
                  gScore[nextIdx] = tentativeG;
                  parent[nextIdx] = curIdx;
                  moveFlags[nextIdx] = (byte)(1 | ((prevDir + 1) << 1));
                  double f = tentativeG + heuristic(wx, nwy, wz, axisIsX, coord, targetY, lo, hi);
                  heap.push(nextIdx, f);
               }
            }
         }
      }

      lastPlannedNodeCount = expanded;
      if (goalIdx < 0) {
         return null;
      }

      List<PlannerMove> path = new ArrayList<>();
      int cur = goalIdx;
      while (cur != startIdx && cur >= 0) {
         int cx = cur / (sizeY * sizeZ);
         int rem = cur % (sizeY * sizeZ);
         int cy = rem / sizeZ;
         int cz = rem % sizeZ;
         boolean isShaft = (moveFlags[cur] & 1) != 0;
         path.add(new PlannerMove(originX + cx, originY + cy, originZ + cz, isShaft));
         if (path.size() > MAX_PATH_STEPS) {
            return null;
         }
         cur = parent[cur];
      }

      Collections.reverse(path);
      return path;
   }

   private static boolean isGoal(int x, int y, int z, boolean axisIsX, int coord, int targetY, int lo, int hi) {
      if (y != targetY) {
         return false;
      }
      return axisIsX ? (z == coord && x >= lo && x <= hi) : (x == coord && z >= lo && z <= hi);
   }

   private static double heuristic(int x, int y, int z, boolean axisIsX, int coord, int targetY, int lo, int hi) {
      int dy = Math.abs(y - targetY);
      int dPerp = axisIsX ? Math.abs(z - coord) : Math.abs(x - coord);
      int axisCoord = axisIsX ? x : z;
      int dAlong = axisCoord < lo ? (lo - axisCoord) : (axisCoord > hi ? (axisCoord - hi) : 0);
      return COST_WALK_TICKS * (dPerp + dAlong + dy);
   }

   private static boolean inBounds(int x, int y, int z, int sx, int sy, int sz) {
      return x >= 0 && x < sx && y >= 0 && y < sy && z >= 0 && z < sz;
   }

   private static int idx(int x, int y, int z, int sizeY, int sizeZ) {
      return (x * sizeY + y) * sizeZ + z;
   }

   private static int dirIndex(Direction d) {
      if (d == Direction.EAST) return 0;
      if (d == Direction.WEST) return 1;
      if (d == Direction.SOUTH) return 2;
      if (d == Direction.NORTH) return 3;
      return -1;
   }

   private static boolean isHeadClear(byte[] grid, int x, int y, int z, int sizeY, int sizeZ) {
      byte f = grid[idx(x, y, z, sizeY, sizeZ)];
      return f != FLAG_UNLOADED && (f & (FLAG_FLUID | FLAG_UNBREAKABLE | FLAG_HAZARD)) == 0;
   }

   /**
    * Models the 3x3 drill slab centered at (nx, ny + 1, nz) perpendicular to move direction d.
    * Returns the count of solid blocks to dig in the slab, or -1 if blocked/unsafe.
    */
   private static int inspectDrillSlab(byte[] grid, int nx, int ny, int nz, int d, int sizeX, int sizeY, int sizeZ) {
      int px = PERP_X[d];
      int pz = PERP_Z[d];
      int centerY = ny + 1;
      int solidCount = 0;

      for (int lat = -1; lat <= 1; lat++) {
         int bx = nx + px * lat;
         int bz = nz + pz * lat;
         if (bx < 1 || bx >= sizeX - 1 || bz < 1 || bz >= sizeZ - 1) {
            return -1;
         }
         for (int vert = -1; vert <= 1; vert++) {
            int by = centerY + vert;
            byte f = grid[idx(bx, by, bz, sizeY, sizeZ)];
            if (f == FLAG_UNLOADED || (f & (FLAG_FLUID | FLAG_UNBREAKABLE | FLAG_HAZARD)) != 0) {
               return -1;
            }
            if ((f & FLAG_SOLID) != 0) {
               solidCount++;
               if (hasAdjacentFluid(grid, bx, by, bz, lat == 0 && vert == -1, sizeY, sizeZ)) {
                  return -1;
               }
            }
         }
      }
      return solidCount;
   }

   private static boolean hasAdjacentFluid(byte[] grid, int x, int y, int z, boolean checkBelow, int sizeY, int sizeZ) {
      for (int d = 0; d < 4; d++) {
         byte f = grid[idx(x + DX[d], y, z + DZ[d], sizeY, sizeZ)];
         if (f != FLAG_UNLOADED && (f & FLAG_FLUID) != 0) {
            return true;
         }
      }
      byte above = grid[idx(x, y + 1, z, sizeY, sizeZ)];
      if (above != FLAG_UNLOADED && (above & FLAG_FLUID) != 0) {
         return true;
      }
      if (checkBelow) {
         byte below = grid[idx(x, y - 1, z, sizeY, sizeZ)];
         if (below != FLAG_UNLOADED && (below & FLAG_FLUID) != 0) {
            return true;
         }
      }
      return false;
   }

   private static boolean isSolidFloor(byte[] grid, int x, int y, int z, int sizeY, int sizeZ) {
      byte f = grid[idx(x, y, z, sizeY, sizeZ)];
      return f != FLAG_UNLOADED && (f & FLAG_SOLID) != 0 && (f & (FLAG_FLUID | FLAG_HAZARD)) == 0;
   }

   private static boolean hasFloorSupport(byte[] grid, int x, int y, int z, int sizeY, int sizeZ) {
      if (isSolidFloor(grid, x, y - 1, z, sizeY, sizeZ)) {
         return true;
      }
      byte f1 = grid[idx(x, y - 1, z, sizeY, sizeZ)];
      return f1 == 0 && isSolidFloor(grid, x, y - 2, z, sizeY, sizeZ);
   }

   /**
    * Models a 3x3 vertical shaft drop from topY down to bottomY.
    * Returns the number of solid blocks in the shaft, or -1 if blocked/unsafe.
    */
   private static int inspectShaft(byte[] grid, int x, int bottomY, int z, int topY, int sizeX, int sizeY, int sizeZ) {
      if (x < 1 || x >= sizeX - 1 || z < 1 || z >= sizeZ - 1) {
         return -1;
      }
      int solidCount = 0;
      for (int y = topY; y >= bottomY; y--) {
         for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
               int bx = x + ox;
               int bz = z + oz;
               byte f = grid[idx(bx, y, bz, sizeY, sizeZ)];
               if (f == FLAG_UNLOADED || (f & (FLAG_FLUID | FLAG_UNBREAKABLE | FLAG_HAZARD)) != 0) {
                  return -1;
               }
               if ((f & FLAG_SOLID) != 0) {
                  if (ox == 0 && oz == 0) {
                     solidCount++;
                  }
                  if (hasAdjacentFluid(grid, bx, y, bz, false, sizeY, sizeZ)) {
                     return -1;
                  }
               }
            }
         }
      }
      return solidCount;
   }

   private static void fillVoxelGrid(ClientWorld world, byte[] grid, int originX, int originY, int originZ, int sizeX, int sizeY, int sizeZ) {
      Mutable pos = new Mutable();
      int bottomY = world.getBottomY();
      int topY = world.getTopYInclusive();

      for (int cx = originX >> 4; cx <= (originX + sizeX - 1) >> 4; cx++) {
         for (int cz = originZ >> 4; cz <= (originZ + sizeZ - 1) >> 4; cz++) {
            int minX = Math.max(originX, cx << 4);
            int maxX = Math.min(originX + sizeX - 1, (cx << 4) + 15);
            int minZ = Math.max(originZ, cz << 4);
            int maxZ = Math.min(originZ + sizeZ - 1, (cz << 4) + 15);
            WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
            if (chunk == null) {
               for (int x = minX; x <= maxX; x++) {
                  for (int y = 0; y < sizeY; y++) {
                     for (int z = minZ; z <= maxZ; z++) {
                        grid[((x - originX) * sizeY + y) * sizeZ + (z - originZ)] = FLAG_UNLOADED;
                     }
                  }
               }
            } else {
               for (int y = Math.max(originY, bottomY); y <= Math.min(originY + sizeY - 1, topY); y++) {
                  ChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                  if (!section.isEmpty()) {
                     for (int x = minX; x <= maxX; x++) {
                        for (int z = minZ; z <= maxZ; z++) {
                           BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                           if (!state.isAir()) {
                              grid[((x - originX) * sizeY + (y - originY)) * sizeZ + (z - originZ)] = getCachedBlockFlags(
                                 world, state, pos.set(x, y, z)
                              );
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static byte getCachedBlockFlags(ClientWorld world, BlockState state, BlockPos pos) {
      if (state.hasBlockEntity()) {
         return computeBlockFlags(world, state, pos);
      }
      byte cached = blockFlagsCache.getByte(state);
      if (cached < 0) {
         cached = computeBlockFlags(world, state, pos);
         blockFlagsCache.put(state, cached);
      }
      return cached;
   }

   private static byte computeBlockFlags(ClientWorld world, BlockState state, BlockPos pos) {
      byte flags = 0;
      FluidState fluid = state.getFluidState();
      if (!fluid.isEmpty()) {
         flags = FLAG_FLUID;
         if (fluid.isIn(FluidTags.LAVA)) {
            flags = FLAG_FLUID | FLAG_LAVA;
         }
      }
      if (!state.getCollisionShape(world, pos).isEmpty()) {
         flags |= FLAG_SOLID;
      }
      if (state.getHardness(world, pos) < 0.0F) {
         flags |= FLAG_UNBREAKABLE;
      }
      if (state.isOf(Blocks.MAGMA_BLOCK) || state.isOf(Blocks.POINTED_DRIPSTONE) || state.isOf(Blocks.CAMPFIRE)) {
         flags |= FLAG_HAZARD;
      }
      return flags;
   }

   private static final class MinHeap {
      private int[] nodes;
      private double[] priorities;
      private int size;

      MinHeap(int initialCapacity) {
         this.nodes = new int[initialCapacity];
         this.priorities = new double[initialCapacity];
      }

      boolean isEmpty() {
         return this.size == 0;
      }

      void push(int node, double priority) {
         if (this.size == this.nodes.length) {
            int newCap = this.nodes.length * 2;
            this.nodes = Arrays.copyOf(this.nodes, newCap);
            this.priorities = Arrays.copyOf(this.priorities, newCap);
         }
         int i = this.size++;
         while (i > 0) {
            int p = (i - 1) >>> 1;
            if (this.priorities[p] <= priority) {
               break;
            }
            this.nodes[i] = this.nodes[p];
            this.priorities[i] = this.priorities[p];
            i = p;
         }
         this.nodes[i] = node;
         this.priorities[i] = priority;
      }

      int pop() {
         int top = this.nodes[0];
         int last = --this.size;
         if (last > 0) {
            int n = this.nodes[last];
            double p = this.priorities[last];
            int i = 0;
            int half = last >>> 1;
            while (i < half) {
               int c = (i << 1) + 1;
               int r = c + 1;
               if (r < last && this.priorities[r] < this.priorities[c]) {
                  c = r;
               }
               if (p <= this.priorities[c]) {
                  break;
               }
               this.nodes[i] = this.nodes[c];
               this.priorities[i] = this.priorities[c];
               i = c;
            }
            this.nodes[i] = n;
            this.priorities[i] = p;
         }
         return top;
      }
   }
}
