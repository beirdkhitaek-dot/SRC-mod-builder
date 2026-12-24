package com.petey.addon.modules;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;

final class TunnelRoutePlanner {
   boolean runMode;
   boolean bouncing;
   boolean hopStepsEnabled;
   double nextHopStepIndex = 1.0E9;
   private boolean canHopStep;
   double lookaheadDist;
   boolean atRouteEnd;
   private int maxFluidGap;
   private int maxLavaGap;
   int unseenChunkRadius = 8;
   private static final int[] DIR_DX = new int[]{0, 0, 1, -1};
   private static final int[] DIR_DZ = new int[]{1, -1, 0, 0};
   boolean hasRoute;
   float routeYaw;
   double straightRun;
   double cornerDistance;
   double raycastRun;
   int pathLength;
   String failureReason = "";
   int unseenChunkScore;
   private int prevGoalX;
   private int prevGoalZ;
   private boolean hasPrevGoal;
   private final boolean[] nodePassesPrevGoal = new boolean[6000];
   private final Long2IntOpenHashMap unseenChunkCache = new Long2IntOpenHashMap();
   private final Mutable mutablePos = new Mutable();
   private final Long2IntOpenHashMap xzToNodeIndex = new Long2IntOpenHashMap();
   private final int[] nodeX = new int[6000];
   private final int[] nodeZ = new int[6000];
   private final int[] nodeY = new int[6000];
   private final int[] nodeParent = new int[6000];
   private final int[] nodeSteps = new int[6000];
   private final int[] nodeDir = new int[6000];
   private final int[] nodeInitialDir = new int[6000];
   private final int[] nodeUnflownSteps = new int[6000];
   private final int[] nodeClearScore = new int[6000];
   private final double[] nodeCost = new double[6000];
   private final boolean[] nodeIsGap = new boolean[6000];
   private final boolean[] nodeClosed = new boolean[6000];
   private final boolean[] nodeInOpenCavern = new boolean[6000];
   private final boolean[] nodeNearLava = new boolean[6000];
   private boolean tempNearLava;
   private int lastGapX;
   private int lastGapZ;
   private int lastGapMaxJump;
   private int lastGapMaxFluidJump;
   private int lastGapMaxLavaJump;
   private int lastGapTicksLeft;
   private double lastGapSpeed;
   private final int[] nodeOpenAreaStreak = new int[6000];
   private final int[] pathNodeIndices = new int[102];
   private final double[] heapCosts = new double[24000];
   private final int[] heapNodes = new int[24000];
   private int nodeCount;
   private int heapSize;
   private int airborneTicks;
   private int startX;
   private int startZ;
   private int startY;
   private int maxGap = 3;
   private ClientWorld world;
   LongOpenHashSet blockedCells = new LongOpenHashSet();
   BlockPos curiousTarget;

   double getCornerDistance() {
      return Math.min(this.cornerDistance, this.raycastRun);
   }

   TunnelRoutePlanner() {
      this.xzToNodeIndex.defaultReturnValue(-1);
   }

   private int getUnseenChunkScore(LongOpenHashSet var1, int var2, int var3) {
      int var4 = var2 >> 4;
      int var5 = var3 >> 4;
      long var6 = (long)var4 << 32 | var5 & 4294967295L;
      int var8 = this.unseenChunkCache.get(var6);
      if (var8 >= 0) {
         return var8;
      } else {
         var8 = countUnseenChunks(var1, var4, var5, this.unseenChunkRadius);
         this.unseenChunkCache.put(var6, var8);
         return var8;
      }
   }

   static int countUnseenChunks(LongOpenHashSet var0, int var1, int var2, int var3) {
      int var4 = Math.max(1, var3 / 8);
      int var5 = 0;

      for (int var6 = -var3; var6 <= var3; var6 += var4) {
         for (int var7 = -var3; var7 <= var3; var7 += var4) {
            if (!var0.contains((long)(var1 + var6) << 32 | var2 + var7 & 4294967295L)) {
               var5 += var4 * var4;
            }
         }
      }

      return var5;
   }

   void reset() {
      this.hasRoute = false;
      this.hasPrevGoal = false;
      this.airborneTicks = 0;
   }

   boolean findAndUpdateRoute(ClientWorld var1, ClientPlayerEntity var2, LongOpenHashSet var3, LongOpenHashSet var4, float var5, double var6) {
      this.world = var1;
      this.maxGap = this.runMode ? 0 : (this.bouncing ? 9 : MathHelper.clamp((int)(var6 * 7.0), 3, 9));
      this.maxFluidGap = this.runMode ? 0 : (this.bouncing ? this.maxGap : (var6 >= 0.6 ? this.maxGap - 1 : 0));
      this.maxLavaGap = this.runMode ? 0 : (this.bouncing ? this.maxGap : Math.max(0, this.maxFluidGap - 1));
      if (this.lastGapTicksLeft > 0 && (this.runMode || var6 < this.lastGapSpeed * 0.7 || --this.lastGapTicksLeft == 0)) {
         this.lastGapTicksLeft = 0;
      }

      this.startX = MathHelper.floor(var2.getX());
      this.startZ = MathHelper.floor(var2.getZ());
      int var8 = MathHelper.floor(var2.getY() + 0.001);
      int var9 = Integer.MIN_VALUE;

      for (int var10 = var8; var10 >= var8 - 4; var10--) {
         if (this.canStandAt(this.startX, var10, this.startZ)) {
            var9 = var10;
            break;
         }
      }

      if (var2.isOnGround()) {
         this.airborneTicks = 0;
      }

      if (var9 != Integer.MIN_VALUE && !var2.isOnGround() && this.hasRoute && var9 < this.startY && ++this.airborneTicks <= 20) {
         this.decayRemainingRun(var2);
         return true;
      } else if (var9 == Integer.MIN_VALUE) {
         if (this.hasRoute && ++this.airborneTicks <= 12) {
            this.decayRemainingRun(var2);
            return true;
         } else {
            this.hasRoute = false;
            this.failureReason = "nothing to stand on";
            return false;
         }
      } else {
         this.airborneTicks = 0;
         this.startY = var9;
         this.runDijkstra(var9, var3);
         float var47 = var5 * (float) (Math.PI / 180.0);
         double var11 = -MathHelper.sin(var47);
         double var13 = MathHelper.cos(var47);
         int var15 = toCardinalDir(var11, var13);
         int var16 = 0;

         for (int var17 = 1; var17 <= 100; var16 = var17++) {
            int var18 = 0;

            for (int var19 = -1; var19 <= 1 && var18 == 0; var19++) {
               int var20 = this.xzToNodeIndex
                  .get(
                     packXZ(
                        this.startX + DIR_DX[var15] * var17 + (((int[])DIR_DZ)[var15] != 0 ? var19 : 0),
                        this.startZ + DIR_DZ[var15] * var17 + (((int[])DIR_DX)[var15] != 0 ? var19 : 0)
                     )
                  );
               var18 = var20 >= 0 && ((boolean[])this.nodeClosed)[var20] ? 1 : 0;
            }

            if (var18 == 0) {
               break;
            }
         }

         int var48 = 0;
         double var49 = var2.getX();
         double var50 = var2.getZ();

         for (int var22 = 1; var22 <= 100; var48 = var22++) {
            int var23 = 0;

            for (int var24 = -1; var24 <= 1 && var23 == 0; var24++) {
               int var25 = this.xzToNodeIndex
                  .get(packXZ(MathHelper.floor(var49 + var11 * var22 - var13 * var24), MathHelper.floor(var50 + var13 * var22 + var11 * var24)));
               var23 = var25 >= 0 && ((boolean[])this.nodeClosed)[var25] ? 1 : 0;
            }

            if (var23 == 0) {
               break;
            }
         }

         this.raycastRun = Math.max(var16, var48);
         int var51 = -1;
         int var52 = 0;
         double var53 = -1.0;
         this.unseenChunkCache.clear();
         this.unseenChunkCache.defaultReturnValue(-1);
         this.nodePassesPrevGoal[0] = false;

         for (int var26 = 0; var26 < this.nodeCount; var26++) {
            if (this.nodeClosed[var26] && !this.nodeIsGap[var26] && !this.nodeInOpenCavern[var26] && this.nodeSteps[var26] >= 6) {
               int var27 = this.nodeClearScore[var26] / 4;
               long var28 = BlockPos.asLong(this.nodeX[var26] >> 1, this.nodeY[var26] >> 1, this.nodeZ[var26] >> 1);
               if (var27 >= 4
                  && !var3.contains(var28)
                  && !this.blockedCells.contains(var28)
                  && this.nodeSteps[var26] - this.nodeUnflownSteps[var26] <= 24
                  && (
                     this.nodeSteps[var26] - this.nodeUnflownSteps[var26] <= 6
                        || var27 >= Math.max(16, 2 * (this.nodeSteps[var26] - this.nodeUnflownSteps[var26]))
                  )) {
                  double var30 = (this.nodeX[var26] - this.startX) * var11 + (this.nodeZ[var26] - this.startZ) * var13;
                  int var32 = var26;

                  for (int var33 = 0; var33 < 12 && ((int[])this.nodeParent)[var32] >= 0; var33++) {
                     var32 = this.nodeParent[var32];
                  }

                  double var63 = this.nodeX[var26] - this.nodeX[var32];
                  double var35 = this.nodeZ[var26] - this.nodeZ[var32];
                  double var37 = Math.hypot(var63, var35);
                  int var39 = var37 < 1.0
                     ? 0
                     : this.getUnseenChunkScore(
                        var4, this.nodeX[var26] + (int)Math.round(var63 / var37 * 160.0), this.nodeZ[var26] + (int)Math.round(var35 / var37 * 160.0)
                     );
                  int var40 = !this.hasPrevGoal
                        || !((boolean[])this.nodePassesPrevGoal)[var26]
                           && Math.abs(this.nodeX[var26] - this.prevGoalX) + Math.abs(this.nodeZ[var26] - this.prevGoalZ) > 10
                     ? 0
                     : 1;
                  double var41 = 0.0;
                  if (this.curiousTarget != null) {
                     double var43 = Math.hypot(this.curiousTarget.getX() - this.startX, this.curiousTarget.getZ() - this.startZ);
                     double var45 = Math.hypot(this.curiousTarget.getX() - this.nodeX[var26], this.curiousTarget.getZ() - this.nodeZ[var26]);
                     if (var43 > 1.0 && var45 < var43 - 8.0) {
                        var41 = 150.0 * (var43 - var45) / var43;
                     }
                  }

                  double var72 = (!(var30 > -2.0) && var40 == 0 ? 0.0 : 300.0)
                     + var39 * 1.0
                     + var27 * (var30 >= 0.6 * ((int[])this.nodeSteps)[var26] ? 2.0 : 1.0)
                     + (var40 != 0 ? 60.0 : 0.0)
                     + var41
                     - this.nodeSteps[var26] * 0.001;
                  if (var72 > var53) {
                     var53 = var72;
                     var51 = var26;
                     var52 = var39;
                  }
               }
            }
         }

         for (int var54 = 0; var54 < this.nodeCount; var54++) {
            if (this.nodeClosed[var54] && this.nodeSteps[var54] < 6) {
               var3.add(BlockPos.asLong(this.nodeX[var54] >> 1, this.nodeY[var54] >> 1, this.nodeZ[var54] >> 1));
            }
         }

         if (var51 < 0) {
            this.hasRoute = false;
            this.hasPrevGoal = false;
            this.failureReason = "no way on";
            return false;
         } else {
            this.unseenChunkScore = var52;
            this.prevGoalX = this.nodeX[var51];
            this.prevGoalZ = this.nodeZ[var51];
            this.hasPrevGoal = true;
            this.pathLength = this.nodeSteps[var51];
            int var55 = var51;

            for (int var57 = this.pathLength; var55 >= 0 && var57 >= 0; var57--) {
               this.pathNodeIndices[var57] = var55;
               var55 = this.nodeParent[var55];
            }

            var55 = (int)(var6 * 13.0) + 3;

            for (int var58 = 1; var58 <= Math.min(this.pathLength, var55); var58++) {
               if (this.nodeIsGap[((int[])this.pathNodeIndices)[var58]]) {
                  if (this.lastGapTicksLeft == 0
                     || Math.abs(this.nodeX[((int[])this.pathNodeIndices)[var58]] - this.lastGapX)
                           + Math.abs(this.nodeZ[((int[])this.pathNodeIndices)[var58]] - this.lastGapZ)
                        > this.lastGapMaxJump + 1) {
                     this.lastGapX = this.nodeX[((int[])this.pathNodeIndices)[var58]];
                     this.lastGapZ = this.nodeZ[((int[])this.pathNodeIndices)[var58]];
                     this.lastGapMaxJump = this.maxGap;
                     this.lastGapMaxFluidJump = this.maxFluidGap;
                     this.lastGapMaxLavaJump = this.maxLavaGap;
                     this.lastGapSpeed = var6;
                  }

                  this.lastGapTicksLeft = 40;
                  break;
               }
            }

            double var59 = this.pathLength;
            double var29 = 1.0E9;
            this.nextHopStepIndex = 1.0E9;

            for (int var31 = 1; var31 < this.pathLength; var31++) {
               if (this.nodeY[((int[])this.pathNodeIndices)[var31]] > this.nodeY[((int[])this.pathNodeIndices)[var31 - 1]]) {
                  int var61 = this.hopStepsEnabled
                        && !this.runMode
                        && ((int[])this.nodeY)[((int[])this.pathNodeIndices)[var31]] == ((int[])this.nodeY)[((int[])this.pathNodeIndices)[var31 - 1]] + 1
                        && var31 + 6 <= this.pathLength
                     ? 1
                     : 0;

                  for (int var64 = var31 + 1; var61 != 0 && var64 <= var31 + 6; var64++) {
                     var61 = ((int[])this.nodeY)[((int[])this.pathNodeIndices)[var64]] == ((int[])this.nodeY)[((int[])this.pathNodeIndices)[var31]]
                           && !((boolean[])this.nodeIsGap)[((int[])this.pathNodeIndices)[var64]]
                        ? 1
                        : 0;
                  }

                  if (var61 != 0) {
                     if (var2.isOnGround()) {
                        this.canHopStep = (var6 >= 0.25 && var31 - 1 >= 3.0 * (var6 + 0.2) + 1.0);
                     }

                     var61 = this.canHopStep ? 1 : 0;
                  }

                  if (var61 == 0) {
                     var59 = var31 - 1;
                     break;
                  }

                  if (this.nextHopStepIndex > 1.0E8) {
                     this.nextHopStepIndex = var31 - 1;
                  }
               } else {
                  if (this.nodeY[((int[])this.pathNodeIndices)[var31]] <= this.nodeY[((int[])this.pathNodeIndices)[var31 - 1]] - 2
                     && !this.hasTwoHighClearance(
                        this.nodeX[((int[])this.pathNodeIndices)[Math.min(var31 + 1, this.pathLength)]],
                        this.nodeY[((int[])this.pathNodeIndices)[var31 - 1]],
                        this.nodeZ[((int[])this.pathNodeIndices)[Math.min(var31 + 1, this.pathLength)]]
                     )) {
                     var59 = var31 - 1;
                     break;
                  }

                  if (var29 > 1.0E8 && var31 >= 4 && var31 + 4 <= this.pathLength) {
                     int var62 = this.pathNodeIndices[var31 - 4];
                     int var65 = this.pathNodeIndices[var31];
                     int var34 = this.pathNodeIndices[var31 + 4];
                     double var67 = this.nodeX[var65] - this.nodeX[var62];
                     double var69 = this.nodeZ[var65] - this.nodeZ[var62];
                     double var70 = this.nodeX[var34] - this.nodeX[var65];
                     double var71 = this.nodeZ[var34] - this.nodeZ[var65];
                     if ((var67 * var70 + var69 * var71) / (Math.hypot(var67, var69) * Math.hypot(var70, var71) + 1.0E-9) < 0.5) {
                        var29 = var31;
                     }
                  }
               }
            }

            this.straightRun = var59;
            this.cornerDistance = Math.min(var29, var59);
            double var60 = var2.getX();
            double var66 = var2.getZ();
            int var68 = Math.min(MathHelper.clamp((int)Math.round(var6 * 30.0), 10, 46), this.pathLength);

            while (
               var68 > 1
                  && !this.hasClearFloorLine(
                     var60, var66, this.nodeX[((int[])this.pathNodeIndices)[var68]] + 0.5, this.nodeZ[((int[])this.pathNodeIndices)[var68]] + 0.5
                  )
            ) {
               var68--;
            }

            double var36 = this.nodeX[((int[])this.pathNodeIndices)[var68]] + 0.5 - var60;
            double var38 = this.nodeZ[((int[])this.pathNodeIndices)[var68]] + 0.5 - var66;
            if (var36 * var36 + var38 * var38 > 0.04) {
               this.routeYaw = (float)Math.toDegrees(Math.atan2(-var36, var38));
            }

            this.lookaheadDist = Math.hypot(var36, var38);
            this.atRouteEnd = (var68 >= this.pathLength);
            this.hasRoute = true;
            return true;
         }
      }
   }

   private void runDijkstra(int var1, LongOpenHashSet var2) {
      this.xzToNodeIndex.clear();
      this.nodeCount = this.heapSize = 0;
      int var3 = this.allocateNode(this.startX, this.startZ, var1, false);
      this.nodeCost[var3] = 0.0;
      this.nodeParent[var3] = this.nodeDir[var3] = this.nodeInitialDir[var3] = -1;
      this.nodeSteps[var3] = this.nodeUnflownSteps[var3] = this.nodeClearScore[var3] = this.nodeOpenAreaStreak[var3] = 0;
      this.nodeInOpenCavern[var3] = false;
      this.heapPush(0.0, var3);

      while (this.heapSize > 0) {
         double var4 = this.heapCosts[0];
         int var6 = this.heapPop();
         if (!this.nodeClosed[var6] && !(var4 > this.nodeCost[var6])) {
            this.nodeClosed[var6] = true;
            if (this.nodeSteps[var6] < 100) {
               for (int var7 = 0; var7 < 4; var7++) {
                  if (!this.nodeIsGap[var6] && !this.nodeNearLava[var6] || var7 == this.nodeDir[var6]) {
                     int var8 = this.nodeX[var6] + DIR_DX[var7];
                     int var9 = this.nodeZ[var6] + DIR_DZ[var7];
                     int var10 = this.nodeY[var6];
                     if (this.isChunkLoaded(var8, var9)) {
                        byte var12 = 0;
                        double var13 = 0.0;
                        int var11;
                        if (this.canStandAt(var8, var10, var9)) {
                           var11 = var10;
                        } else if (!this.nodeIsGap[var6]
                           && this.isPassable(this.nodeX[var6], var10 + 2, this.nodeZ[var6])
                           && this.canStandAt(var8, var10 + 1, var9)) {
                           var11 = var10 + 1;
                           var13 = 4.0;
                        } else {
                           if (!this.hasTwoHighClearance(var8, var10, var9)) {
                              continue;
                           }

                           if (this.canCrossGap(var8, var10, var9, var7)) {
                              var11 = var10;
                              var12 = 1;
                              var13 = 1.0;
                           } else {
                              int var15 = 1;

                              while (var15 < 3 && this.isPassable(var8, var10 - var15 - 1, var9)) {
                                 var15++;
                              }

                              if (this.nodeIsGap[var6] || !this.canStandAt(var8, var10 - var15, var9)) {
                                 continue;
                              }

                              var11 = var10 - var15;
                              var13 = 4.0;
                           }
                        }

                        double var27 = this.evaluateStepCost(var8, var11, var9, var7, (var12 != 0), this.nodeIsGap[var6]);
                        boolean var17 = this.tempNearLava;
                        if (!(var27 >= 1000000.0) && (var27 != 0.0 || !this.isWideOpenFloor(var8, var11, var9))) {
                           int var18 = var12 == 0 && this.isOpenCavern(var8, var11, var9) ? 1 : 0;
                           int var19 = var18 != 0 ? this.nodeOpenAreaStreak[var6] + 1 : 0;
                           if (var19 <= 10) {
                              double var20 = var4 + 1.0 + var13 + var27 + (((int[])this.nodeDir)[var6] >= 0 && var7 != ((int[])this.nodeDir)[var6] ? 0.8 : 0.0);
                              if (!(var20 > 170.0)) {
                                 int var22 = this.xzToNodeIndex.get(packXZ(var8, var9));
                                 if (var22 < 0) {
                                    if (this.nodeCount >= 6000) {
                                       continue;
                                    }

                                    var22 = this.allocateNode(var8, var9, var11, (var12 != 0));
                                    this.nodeCost[var22] = Double.MAX_VALUE;
                                 } else if (this.nodeY[var22] != var11 || this.nodeIsGap[var22] != (var12 != 0)) {
                                    continue;
                                 }

                                 if (var20 < this.nodeCost[var22]) {
                                    this.nodeCost[var22] = var20;
                                    this.nodeParent[var22] = var6;
                                    this.nodeSteps[var22] = this.nodeSteps[var6] + 1;
                                    long var23 = BlockPos.asLong(var8 >> 1, var11 >> 1, var9 >> 1);
                                    boolean var25 = var2.contains(var23);
                                    int var26 = !var25 && this.blockedCells.contains(var23) ? 1 : 0;
                                    this.nodeUnflownSteps[var22] = this.nodeUnflownSteps[var6] + (var25 ? 0 : 1);
                                    this.nodeClearScore[var22] = this.nodeClearScore[var6]
                                       + (!var25 && var26 == 0 && var18 == 0 ? (this.isPassable(var8, var11 + 2, var9) ? 4 : 1) : 0);
                                    this.nodeInOpenCavern[var22] = (var18 != 0);
                                    this.nodeNearLava[var22] = var17;
                                    this.nodeOpenAreaStreak[var22] = var19;
                                    this.nodePassesPrevGoal[var22] = !(!((boolean[])this.nodePassesPrevGoal)[var6]
                                          && (!this.hasPrevGoal || var8 != this.prevGoalX || var9 != this.prevGoalZ));
                                    this.nodeDir[var22] = var7;
                                    this.nodeInitialDir[var22] = ((int[])this.nodeSteps)[var22] < 5
                                       ? -1
                                       : (
                                          ((int[])this.nodeSteps)[var22] == 5
                                             ? toCardinalDir(this.nodeX[var22] - this.startX, this.nodeZ[var22] - this.startZ)
                                             : this.nodeInitialDir[var6]
                                       );
                                    this.heapPush(var20, var22);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   int probeTunnelFrom(ClientWorld var1, int var2, int var3, int var4, LongOpenHashSet var5) {
      this.world = var1;
      this.startX = var2;
      this.startZ = var4;
      this.hasPrevGoal = false;
      if (!this.canStandAt(var2, var3, var4)) {
         return 0;
      } else {
         this.startY = var3;
         this.runDijkstra(var3, var5);
         int var6 = -1;
         int var7 = 0;

         for (int var8 = 0; var8 < this.nodeCount; var8++) {
            if (this.nodeClosed[var8] && !this.nodeIsGap[var8] && !this.nodeInOpenCavern[var8] && this.nodeSteps[var8] >= 6) {
               int var9 = this.nodeClearScore[var8] / 4;
               int var10 = this.nodeSteps[var8] - this.nodeUnflownSteps[var8];
               long var11 = BlockPos.asLong(this.nodeX[var8] >> 1, this.nodeY[var8] >> 1, this.nodeZ[var8] >> 1);
               if (var9 >= 4
                  && !var5.contains(var11)
                  && !this.blockedCells.contains(var11)
                  && var10 <= 24
                  && (var10 <= 6 || var9 >= Math.max(16, 2 * var10))
                  && var9 > var7) {
                  var7 = var9;
                  var6 = var8;
               }
            }
         }

         if (var6 < 0) {
            return 0;
         } else {
            this.pathLength = this.nodeSteps[var6];
            int var13 = var6;

            for (int var14 = this.pathLength; var13 >= 0 && var14 >= 0; var14--) {
               this.pathNodeIndices[var14] = var13;
               var13 = this.nodeParent[var13];
            }

            return var7;
         }
      }
   }

   int getPathX(int var1) {
      return this.nodeX[((int[])this.pathNodeIndices)[var1]];
   }

   int getPathY(int var1) {
      return this.nodeY[((int[])this.pathNodeIndices)[var1]];
   }

   int getPathZ(int var1) {
      return this.nodeZ[((int[])this.pathNodeIndices)[var1]];
   }

   private boolean hasClearFloorLine(double var1, double var3, double var5, double var7) {
      double var9 = var5 - var1;
      double var11 = var7 - var3;
      int var13 = Math.max(1, (int)Math.ceil(Math.hypot(var9, var11) / 0.4));

      for (int var14 = 2; var14 <= var13; var14++) {
         double var15 = var1 + var9 * var14 / var13;
         double var17 = var3 + var11 * var14 / var13;

         for (int var19 = 0; var19 < 4; var19++) {
            double var20 = this.bouncing ? 0.42 : 0.36;
            int var22 = this.xzToNodeIndex
               .get(packXZ(MathHelper.floor(var15 + ((var19 & 1) == 0 ? -var20 : var20)), MathHelper.floor(var17 + ((var19 & 2) == 0 ? -var20 : var20))));
            if (var22 < 0 || !this.nodeClosed[var22] || this.nodeY[var22] > this.startY) {
               return false;
            }
         }
      }

      return true;
   }

   private boolean canCrossGap(int var1, int var2, int var3, int var4) {
      int var5 = this.world.getFluidState(this.mutablePos.set(var1, var2 - 1, var3)).isEmpty()
            && this.world.getFluidState(this.mutablePos.set(var1, var2 - 2, var3)).isEmpty()
         ? 0
         : 1;
      int var6 = !this.isLava(var1, var2 - 1, var3) && !this.isLava(var1, var2 - 2, var3) ? 0 : 1;
      int var7 = this.lastGapTicksLeft > 0 && Math.abs(var1 - this.lastGapX) + Math.abs(var3 - this.lastGapZ) <= this.lastGapMaxJump + 1 ? 1 : 0;
      int var8 = var7 != 0 ? Math.max(this.maxGap, this.lastGapMaxJump) : this.maxGap;
      int var9 = var7 != 0 ? Math.max(this.maxFluidGap, this.lastGapMaxFluidJump) : this.maxFluidGap;
      int var10 = var7 != 0 ? Math.max(this.maxLavaGap, this.lastGapMaxLavaJump) : this.maxLavaGap;

      for (int var11 = 1; var11 <= var8; var11++) {
         if (var5 != 0 && var11 > var9 || var6 != 0 && var11 > var10) {
            return false;
         }

         int var12 = var1 + DIR_DX[var4] * var11;
         int var13 = var3 + DIR_DZ[var4] * var11;
         if (this.canStandAt(var12, var2, var13)) {
            return true;
         }

         if (!this.hasTwoHighClearance(var12, var2, var13)) {
            return false;
         }

         var5 |= this.world.getFluidState(this.mutablePos.set(var12, var2 - 1, var13)).isEmpty()
               && this.world.getFluidState(this.mutablePos.set(var12, var2 - 2, var13)).isEmpty()
            ? 0
            : 1;
         var6 |= !this.isLava(var12, var2 - 1, var13) && !this.isLava(var12, var2 - 2, var13) ? 0 : 1;
      }

      return false;
   }

   private double evaluateStepCost(int var1, int var2, int var3, int var4, boolean var5, boolean var6) {
      double var7 = 0.0;
      this.tempNearLava = false;
      if (this.isLava(var1, var2 + 2, var3)) {
         return 1000000.0;
      } else {
         int var9 = var1 + DIR_DX[var4];
         int var10 = var3 + DIR_DZ[var4];
         int var11 = 0;

         for (int var12 = 0; var12 < 4; var12++) {
            int var13 = var1 + DIR_DX[var12];
            int var14 = var3 + DIR_DZ[var12];
            BlockState var15 = this.world.getBlockState(this.mutablePos.set(var13, var2, var14));
            if (!var15.getFluidState().isEmpty()) {
               if (var15.getFluidState().isIn(FluidTags.LAVA)) {
                  return 1000000.0;
               }

               var7 += 40.0;
            } else {
               if (this.isLava(var13, var2 + 1, var14)) {
                  return 1000000.0;
               }

               if (!var5 && this.isLava(var13, var2 - 1, var14)) {
                  int var16 = ((int[])DIR_DX)[var12] == -((int[])DIR_DX)[var4] && ((int[])DIR_DZ)[var12] == -((int[])DIR_DZ)[var4] ? 1 : 0;
                  if (var12 == var4) {
                     if (var11 == 0) {
                        var11 = this.hasTwoHighClearance(var9, var2, var10) && !this.canStandAt(var9, var2, var10) && this.canCrossGap(var9, var2, var10, var4)
                           ? 1
                           : 2;
                     }

                     if (var11 != 1) {
                        return 1000000.0;
                     }
                  } else if (var16 == 0 || !var6) {
                     return 1000000.0;
                  }

                  this.tempNearLava = true;
               }

               if (!var15.getCollisionShape(this.world, this.mutablePos).isEmpty() || !this.isPassable(var13, var2 + 1, var14)) {
                  var7 += 0.35;
               }
            }
         }

         for (byte var17 = -1; var17 <= 1; var17 += 2) {
            for (byte var18 = -1; var18 <= 1; var18 += 2) {
               if (this.isLava(var1 + var17, var2, var3 + var18)) {
                  return 1000000.0;
               }

               if (!var5 && this.isLava(var1 + var17, var2 - 1, var3 + var18)) {
                  int var19 = ((int[])DIR_DX)[var4] != 0 ? (var17 == ((int[])DIR_DX)[var4] ? 1 : 0) : (var18 == ((int[])DIR_DZ)[var4] ? 1 : 0);
                  if (var19 == 0) {
                     if (!var6) {
                        return 1000000.0;
                     }
                  } else {
                     if (var11 == 0) {
                        var11 = this.hasTwoHighClearance(var9, var2, var10) && !this.canStandAt(var9, var2, var10) && this.canCrossGap(var9, var2, var10, var4)
                           ? 1
                           : 2;
                     }

                     if (var11 != 1) {
                        return 1000000.0;
                     }
                  }

                  this.tempNearLava = true;
               }
            }
         }

         return var7;
      }
   }

   private boolean isLava(int var1, int var2, int var3) {
      return this.world.getFluidState(this.mutablePos.set(var1, var2, var3)).isIn(FluidTags.LAVA);
   }

   private boolean isOpenCavern(int var1, int var2, int var3) {
      if (this.isPassable(var1, var2 + 2, var3) && this.isPassable(var1, var2 + 3, var3)) {
         int var4 = 0;

         for (int var5 = 0; var5 < 4 && var4 < 2; var5++) {
            int var6 = var1 + DIR_DX[var5];
            int var7 = var3 + DIR_DZ[var5];
            if (this.isPassable(var6, var2 + 1, var7) && this.isPassable(var6, var2 + 2, var7) && this.isPassable(var6, var2 + 3, var7)) {
               var4++;
            }
         }

         return (var4 >= 2);
      } else {
         return false;
      }
   }

   private boolean isWideOpenFloor(int var1, int var2, int var3) {
      for (byte var4 = -2; var4 <= 2; var4 += 2) {
         for (byte var5 = -2; var5 <= 2; var5 += 2) {
            if ((var4 != 0 || var5 != 0) && !this.hasTwoHighClearance(var1 + var4, var2, var3 + var5)) {
               return false;
            }
         }
      }

      return true;
   }

   private static int toCardinalDir(double var0, double var2) {
      return Math.abs(var0) > Math.abs(var2) ? (var0 > 0.0 ? 2 : 3) : (var2 > 0.0 ? 0 : 1);
   }

   private int allocateNode(int var1, int var2, int var3, boolean var4) {
      int var5 = this.nodeCount++;
      this.nodeX[var5] = var1;
      this.nodeZ[var5] = var2;
      this.nodeY[var5] = var3;
      this.nodeIsGap[var5] = var4;
      this.nodeNearLava[var5] = false;
      this.nodeClosed[var5] = false;
      this.xzToNodeIndex.put(packXZ(var1, var2), var5);
      return var5;
   }

   private static long packXZ(int var0, int var1) {
      return (long)var0 << 32 | var1 & 4294967295L;
   }

   private void heapPush(double var1, int var3) {
      if (this.heapSize < this.heapNodes.length) {
         int var4 = this.heapSize++;

         while (var4 > 0) {
            int var5 = var4 - 1 >> 1;
            if (this.heapCosts[var5] <= var1) {
               break;
            }

            this.heapCosts[var4] = this.heapCosts[var5];
            this.heapNodes[var4] = this.heapNodes[var5];
            var4 = var5;
         }

         this.heapCosts[var4] = var1;
         this.heapNodes[var4] = var3;
      }
   }

   private int heapPop() {
      int var1 = this.heapNodes[0];
      double var2 = this.heapCosts[--this.heapSize];
      int var4 = this.heapNodes[this.heapSize];
      int var5 = 0;

      while (true) {
         int var6 = var5 * 2 + 1;
         if (var6 >= this.heapSize) {
            break;
         }

         if (var6 + 1 < this.heapSize && this.heapCosts[var6 + 1] < this.heapCosts[var6]) {
            var6++;
         }

         if (this.heapCosts[var6] >= var2) {
            break;
         }

         this.heapCosts[var5] = this.heapCosts[var6];
         this.heapNodes[var5] = this.heapNodes[var6];
         var5 = var6;
      }

      this.heapCosts[var5] = var2;
      this.heapNodes[var5] = var4;
      return var1;
   }

   private boolean isChunkLoaded(int var1, int var2) {
      return (this.world.getChunkManager().getWorldChunk(var1 >> 4, var2 >> 4) != null);
   }

   private boolean isPassable(int var1, int var2, int var3) {
      BlockState var4 = this.world.getBlockState(this.mutablePos.set(var1, var2, var3));
      return (var4.getCollisionShape(this.world, this.mutablePos).isEmpty() && var4.getFluidState().isEmpty());
   }

   boolean isVisitedAt(int var1, int var2, int var3) {
      int var4 = this.xzToNodeIndex.get(packXZ(var1, var3));
      return (var4 >= 0 && ((boolean[])this.nodeClosed)[var4] && ((int[])this.nodeY)[var4] == var2);
   }

   private void decayRemainingRun(ClientPlayerEntity var1) {
      double var2 = var1.getVelocity().horizontalLength();
      this.straightRun = Math.max(0.0, this.straightRun - var2);
      this.cornerDistance = Math.max(0.0, this.cornerDistance - var2);
      this.raycastRun = Math.max(0.0, this.raycastRun - var2);
   }

   private boolean hasTwoHighClearance(int var1, int var2, int var3) {
      return (this.isPassable(var1, var2, var3) && this.isPassable(var1, var2 + 1, var3));
   }

   private boolean canStandAt(int var1, int var2, int var3) {
      if (!this.hasTwoHighClearance(var1, var2, var3)) {
         return false;
      } else {
         BlockState var4 = this.world.getBlockState(this.mutablePos.set(var1, var2 - 1, var3));
         return (var4.getFluidState().isEmpty() && !var4.getCollisionShape(this.world, this.mutablePos).isEmpty());
      }
   }
}
