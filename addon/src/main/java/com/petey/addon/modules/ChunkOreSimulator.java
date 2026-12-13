package com.petey.addon.modules;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.biome.GenerationSettings;
import net.minecraft.world.gen.feature.OreFeature;
import net.minecraft.world.gen.feature.OreFeatureConfig;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.feature.OreFeatureConfig.Target;

final class ChunkOreSimulator {
   final OreWorldAccess worldAccess;
   final List<SimulatedOre> foundOres;
   final Long2ObjectOpenHashMap<BlockState> placedStates;
   final Function<BlockPos, BlockState> blockStateLookup;
   final OreSimMinerEngine engine;

   ChunkOreSimulator(OreSimMinerEngine var1, OreWorldAccess var2) {
      this.engine = var1;
      this.foundOres = new ArrayList<>();
      this.placedStates = new Long2ObjectOpenHashMap<>();
      this.blockStateLookup = this::getBlockStateAt;
      this.worldAccess = var2;
   }

   void applyPlacementModifiers(OreFeatureEntry var1, int var2, int var3, int var4, int var5, ChunkRandom var6) {
      if (var2 == var1.mods().length) {
         this.generateVein(var1, var3, var4, var5, var6);
      } else {
         PlacementStep var7 = var1.mods()[var2];
         switch (var7.step()) {
            case COUNT:
               int var10 = var7.count().get(var6);

               for (int var11 = 0; var11 < var10; var11++) {
                  this.applyPlacementModifiers(var1, var2 + 1, var3, var4, var5, var6);
               }
               break;
            case RARITY:
               if (var6.nextFloat() < 1.0F / var7.chance()) {
                  this.applyPlacementModifiers(var1, var2 + 1, var3, var4, var5, var6);
               }
               break;
            case SQUARE:
               int var8 = var6.nextInt(16) + var3;
               int var9 = var6.nextInt(16) + var5;
               this.applyPlacementModifiers(var1, var2 + 1, var8, var4, var9, var6);
               break;
            case HEIGHT:
               this.applyPlacementModifiers(var1, var2 + 1, var3, var7.height().get(var6, this.engine.heightContext), var5, var6);
               break;
            case BIOME:
               if (this.isFeatureAllowedInBiome(var3, var4, var5, var1.placed())) {
                  this.applyPlacementModifiers(var1, var2 + 1, var3, var4, var5, var6);
               }
         }
      }
   }

   boolean isFeatureAllowedInBiome(int var1, int var2, int var3, PlacedFeature var4) {
      GenerationSettings var5 = (GenerationSettings)this.engine
         .biomeGenerationSettingsById
         .get(this.worldAccess.getBiomeId(var1, var2, var3, -6209571963685870026L));
      return (var5 != null && var5.isFeatureAllowed(var4));
   }

   BlockState getBlockState(int var1, int var2, int var3) {
      BlockState var4 = (BlockState)this.placedStates.get(BlockPos.asLong(var1, var2, var3));
      if (var4 != null) {
         return var4;
      } else if (var2 >= this.engine.minY && var2 < this.engine.maxY) {
         BlockState var5 = this.worldAccess.getBlockState(var1, var2, var3, 5854545958568732512L);
         if (var5 == null) {
            return var2 < 0 ? this.engine.deepslateState : this.engine.stoneState;
         } else {
            Block var6 = var5.getBlock();
            if (!this.engine.oreReplacementCache.containsKey(var6)) {
               String var7 = OreSimMinerEngine.getBlockPath(var5);
               this.engine
                  .oreReplacementCache
                  .put(var6, !var7.endsWith("_ore") ? null : (var7.startsWith("deepslate_") ? this.engine.deepslateState : this.engine.stoneState));
            }

            BlockState var8 = (BlockState)this.engine.oreReplacementCache.get(var6);
            return var8 != null ? var8 : var5;
         }
      } else {
         return this.engine.airState;
      }
   }

   void generateVein(OreFeatureEntry var1, int var2, int var3, int var4, ChunkRandom var5) {
      int var6 = var1.config().size;
      float var7 = var5.nextFloat() * (float) Math.PI;
      float var8 = var6 / 8.0F;
      int var9 = MathHelper.ceil((var6 / 16.0F * 2.0F + 1.0F) / 2.0F);
      double var10 = var2 + Math.sin(var7) * var8;
      double var12 = var2 - Math.sin(var7) * var8;
      double var14 = var4 + Math.cos(var7) * var8;
      double var16 = var4 - Math.cos(var7) * var8;
      double var18 = var3 + var5.nextInt(3) - 2;
      double var20 = var3 + var5.nextInt(3) - 2;
      int var22 = var2 - MathHelper.ceil(var8) - var9;
      int var23 = var3 - 2 - var9;
      int var24 = var4 - MathHelper.ceil(var8) - var9;
      int var25 = 2 * (MathHelper.ceil(var8) + var9);
      int var26 = 2 * (2 + var9);

      for (int var27 = var22; var27 <= var22 + var25; var27++) {
         for (int var28 = var24; var28 <= var24 + var25; var28++) {
            if (var23 <= this.worldAccess.getTopY(var27, var28, 2904387666773166133L)) {
               this.generateVeinPart(var1, var5, var10, var12, var14, var16, var18, var20, var22, var23, var24, var25, var26);
               return;
            }
         }
      }
   }

   void generateVeinPart(
      OreFeatureEntry var1,
      ChunkRandom var2,
      double var3,
      double var5,
      double var7,
      double var9,
      double var11,
      double var13,
      int var15,
      int var16,
      int var17,
      int var18,
      int var19
   ) {
      OreFeatureConfig var20 = var1.config();
      BitSet var21 = new BitSet(var18 * var19 * var18);
      Mutable var22 = new Mutable();
      int var23 = var20.size;
      double[] var24 = new double[var23 * 4];

      for (int var25 = 0; var25 < var23; var25++) {
         float var26 = (float)var25 / var23;
         double var27 = MathHelper.lerp(var26, var3, var5);
         double var29 = MathHelper.lerp(var26, var11, var13);
         double var31 = MathHelper.lerp(var26, var7, var9);
         double var33 = var2.nextDouble() * var23 / 16.0;
         double var35 = ((MathHelper.sin((float) Math.PI * var26) + 1.0F) * var33 + 1.0) / 2.0;
         var24[var25 * 4] = var27;
         var24[var25 * 4 + 1] = var29;
         var24[var25 * 4 + 2] = var31;
         var24[var25 * 4 + 3] = var35;
      }

      for (int var55 = 0; var55 < var23 - 1; var55++) {
         if (!(var24[var55 * 4 + 3] <= 0.0)) {
            for (int var57 = var55 + 1; var57 < var23; var57++) {
               if (!(var24[var57 * 4 + 3] <= 0.0)) {
                  double var59 = var24[var55 * 4] - var24[var57 * 4];
                  double var60 = var24[var55 * 4 + 1] - var24[var57 * 4 + 1];
                  double var61 = var24[var55 * 4 + 2] - var24[var57 * 4 + 2];
                  double var62 = var24[var55 * 4 + 3] - var24[var57 * 4 + 3];
                  if (var62 * var62 > var59 * var59 + var60 * var60 + var61 * var61) {
                     if (var62 > 0.0) {
                        var24[var57 * 4 + 3] = -1.0;
                     } else {
                        var24[var55 * 4 + 3] = -1.0;
                     }
                  }
               }
            }
         }
      }

      for (int var56 = 0; var56 < var23; var56++) {
         double var58 = var24[var56 * 4 + 3];
         if (!(var58 < 0.0)) {
            double var28 = var24[var56 * 4];
            double var30 = var24[var56 * 4 + 1];
            double var32 = var24[var56 * 4 + 2];
            int var34 = Math.max(MathHelper.floor(var28 - var58), var15);
            int var63 = Math.max(MathHelper.floor(var30 - var58), var16);
            int var36 = Math.max(MathHelper.floor(var32 - var58), var17);
            int var37 = Math.max(MathHelper.floor(var28 + var58), var34);
            int var38 = Math.max(MathHelper.floor(var30 + var58), var63);
            int var39 = Math.max(MathHelper.floor(var32 + var58), var36);

            for (int var40 = var34; var40 <= var37; var40++) {
               double var41 = (var40 + 0.5 - var28) / var58;
               if (var41 * var41 < 1.0) {
                  for (int var43 = var63; var43 <= var38; var43++) {
                     double var44 = (var43 + 0.5 - var30) / var58;
                     if (var41 * var41 + var44 * var44 < 1.0) {
                        for (int var46 = var36; var46 <= var39; var46++) {
                           double var47 = (var46 + 0.5 - var32) / var58;
                           if (var41 * var41 + var44 * var44 + var47 * var47 < 1.0 && var43 >= this.engine.minY && var43 < this.engine.maxY) {
                              int var49 = var40 - var15 + (var43 - var16) * var18 + (var46 - var17) * var18 * var19;
                              if (!var21.get(var49)) {
                                 var21.set(var49);
                                 var22.set(var40, var43, var46);
                                 BlockState var50 = this.getBlockState(var40, var43, var46);

                                 for (Target var52 : var20.targets) {
                                    if (OreFeature.shouldPlace(var50, this.blockStateLookup, var2, var20, var52, var22)) {
                                       long var53 = BlockPos.asLong(var40, var43, var46);
                                       this.placedStates.put(var53, var52.state);
                                       this.foundOres.add(new SimulatedOre(var53, var1.kind()));
                                       break;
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
   }

   private BlockState getBlockStateAt(BlockPos var1) {
      return this.getBlockState(var1.getX(), var1.getY(), var1.getZ());
   }
}
