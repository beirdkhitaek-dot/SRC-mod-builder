package com.petey.addon.modules;

import com.petey.addon.map.DonutRegions;
import com.petey.addon.map.DonutRegions.Spot;
import com.petey.core.esp.ChunkScanner.Consumer;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.LongPredicate;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;

final class BaseClusterScanner {
   private static final Set COMMON_BASE_BLOCKS = Set.of(
      Blocks.ENDER_CHEST,
      Blocks.HOPPER,
      Blocks.CRAFTING_TABLE,
      Blocks.FURNACE,
      Blocks.BLAST_FURNACE,
      Blocks.SMOKER,
      Blocks.GLASS,
      Blocks.GLASS_PANE,
      Blocks.TINTED_GLASS,
      Blocks.PISTON,
      Blocks.STICKY_PISTON,
      Blocks.OBSERVER,
      Blocks.REDSTONE_WIRE,
      Blocks.REPEATER,
      Blocks.COMPARATOR,
      Blocks.DISPENSER,
      Blocks.DROPPER,
      Blocks.REDSTONE_LAMP,
      Blocks.NOTE_BLOCK,
      Blocks.TARGET,
      Blocks.DAYLIGHT_DETECTOR,
      Blocks.CRAFTER,
      Blocks.IRON_BLOCK,
      Blocks.GOLD_BLOCK,
      Blocks.DIAMOND_BLOCK,
      Blocks.EMERALD_BLOCK,
      Blocks.NETHERITE_BLOCK,
      Blocks.LAPIS_BLOCK,
      Blocks.REDSTONE_BLOCK,
      Blocks.ANVIL,
      Blocks.CHIPPED_ANVIL,
      Blocks.DAMAGED_ANVIL,
      Blocks.ENCHANTING_TABLE,
      Blocks.BEACON,
      Blocks.GLOWSTONE,
      Blocks.SEA_LANTERN,
      Blocks.TORCH,
      Blocks.WALL_TORCH,
      Blocks.LANTERN,
      Blocks.REDSTONE_TORCH,
      Blocks.REDSTONE_WALL_TORCH,
      Blocks.LECTERN,
      Blocks.CARTOGRAPHY_TABLE,
      Blocks.FLETCHING_TABLE,
      Blocks.SMITHING_TABLE,
      Blocks.LOOM,
      Blocks.STONECUTTER,
      Blocks.GRINDSTONE,
      Blocks.COMPOSTER,
      Blocks.RESPAWN_ANCHOR,
      Blocks.END_ROD
   );
   private static final Set STORAGE_LIKE_BLOCKS = Set.of(
      Blocks.CHEST,
      Blocks.TRAPPED_CHEST,
      Blocks.BARREL,
      Blocks.SPAWNER,
      Blocks.RAIL,
      Blocks.POWERED_RAIL,
      Blocks.BOOKSHELF,
      Blocks.CHISELED_BOOKSHELF,
      Blocks.SOUL_LANTERN,
      Blocks.CANDLE,
      Blocks.DECORATED_POT
   );
   private volatile Set<Block> ignoredOverabundantBlocks = Set.of();
   private final Supplier thresholdsSupplier;
   final Long2ObjectOpenHashMap<Block> trackedBlocks = new Long2ObjectOpenHashMap<>();
   private volatile List<long[]> detectedClustersSummary = List.of();
   private final LongOpenHashSet reportedClusterChunkKeys = new LongOpenHashSet();
   private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5L)).build();
   final Consumer chunkConsumer = new BaseBlockConsumer(this);

   Set<Block> getIgnoredBlocks() {
      return this.ignoredOverabundantBlocks;
   }

   BaseClusterScanner(Supplier var1) {
      this.thresholdsSupplier = var1;
   }

   static boolean isShulkerBox(Block var0) {
      return var0.getDefaultState().isIn(BlockTags.SHULKER_BOXES);
   }

   private static boolean meetsClusterThresholds(Map<Block, Integer> var0, Map<Block, Integer> var1) {
      int var2 = 0;

      for (Entry<Block, Integer> var4 : var0.entrySet()) {
         if (isShulkerBox(var4.getKey())) {
            var2 += var4.getValue();
         }
      }

      for (Entry<Block, Integer> var7 : var0.entrySet()) {
         Integer var5 = var1.get(var7.getKey());
         if (var5 != null && (isShulkerBox(var7.getKey()) ? var2 : var7.getValue()) >= var5) {
            return true;
         }
      }

      return false;
   }

   static boolean isGriefOrStorageMarker(Block var0) {
      return STORAGE_LIKE_BLOCKS.contains(var0);
   }

   boolean isTrackedBlock(Block var1) {
      return ((Map)this.thresholdsSupplier.get()).containsKey(var1);
   }

   BlockPos findNearestLargeCluster(BlockPos var1, LongOpenHashSet var2) {
      BlockPos var3 = null;
      double var4 = Double.MAX_VALUE;

      for (long[] var7 : this.detectedClustersSummary) {
         if (var7[1] >= 20L) {
            BlockPos var8 = BlockPos.fromLong(var7[0]);
            if (!var2.contains(BlockPos.asLong(var8.getX() >> 4, var8.getY() >> 4, var8.getZ() >> 4))) {
               double var9 = Math.sqrt(var8.getSquaredDistance(var1));
               if (var9 >= 24.0 && var9 <= 150.0 && var9 < var4) {
                  var4 = var9;
                  var3 = var8;
               }
            }
         }
      }

      return var3;
   }

   void clear() {
      synchronized (this.trackedBlocks) {
         this.trackedBlocks.clear();
      }

      this.reportedClusterChunkKeys.clear();
   }

   List<DetectedBase> scanClusters(ClientWorld var1, LongPredicate var2, LongPredicate var3) {
      Long2ObjectOpenHashMap<Block> var4;
      synchronized (this.trackedBlocks) {
         var4 = new Long2ObjectOpenHashMap<>(this.trackedBlocks);
      }

      Mutable var36 = new Mutable();
      var4.long2ObjectEntrySet().removeIf(e -> isStaleTrackedBlock(var1, var36, e));
      ArrayList<DetectedBase> var6 = new ArrayList<>();
      ArrayList<long[]> var7 = new ArrayList<>();
      LongOpenHashSet var8 = new LongOpenHashSet();
      Map<Block, Integer> var9 = (Map<Block, Integer>)this.thresholdsSupplier.get();
      HashMap<Block, Integer> var10 = new HashMap<>();
      ObjectIterator var11 = var4.long2ObjectEntrySet().iterator();

      while (var11.hasNext()) {
         it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry var12 = (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry)var11.next();
         if (var9.containsKey(var12.getValue())) {
            var10.merge((Block)var12.getValue(), 1, Integer::sum);
         }
      }

      HashSet<Block> var37 = new HashSet<>();

      for (Entry<Block, Integer> var13 : var10.entrySet()) {
         if (var13.getValue() > 5000) {
            var37.add(var13.getKey());
         }
      }

      this.ignoredOverabundantBlocks = var37;
      Long2ObjectOpenHashMap<List<Long>> var39 = new Long2ObjectOpenHashMap<>();
      ObjectIterator var40 = var4.long2ObjectEntrySet().iterator();

      while (var40.hasNext()) {
         it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry var14 = (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry)var40.next();
         if (var9.containsKey(var14.getValue()) && !var37.contains(var14.getValue())) {
            long var15 = var14.getLongKey();
            ((List)var39.computeIfAbsent(
                  BlockPos.asLong(
                     Math.floorDiv(BlockPos.unpackLongX(var15), 7),
                     Math.floorDiv(BlockPos.unpackLongY(var15), 7),
                     Math.floorDiv(BlockPos.unpackLongZ(var15), 7)
                  ),
                  BaseClusterScanner::newLongList
               ))
               .add(var15);
         }
      }

      var40 = var4.long2ObjectEntrySet().iterator();

      while (var40.hasNext()) {
         it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry var42 = (it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry)var40.next();
         long var43 = var42.getLongKey();
         if (!var8.contains(var43) && var9.containsKey(var42.getValue()) && !var37.contains(var42.getValue())) {
            ArrayList<Long> var17 = new ArrayList<>();
            ArrayList<Long> var18 = new ArrayList<>();
            var18.add(var43);
            var8.add(var43);

            while (!var18.isEmpty()) {
               long var19 = (Long)var18.remove(var18.size() - 1);
               var17.add(var19);
               int var21 = BlockPos.unpackLongX(var19);
               int var22 = BlockPos.unpackLongY(var19);
               int var23 = BlockPos.unpackLongZ(var19);
               int var24 = Math.floorDiv(var21, 7);
               int var25 = Math.floorDiv(var22, 7);
               int var26 = Math.floorDiv(var23, 7);

               for (int var27 = -1; var27 <= 1; var27++) {
                  for (int var28 = -1; var28 <= 1; var28++) {
                     for (int var29 = -1; var29 <= 1; var29++) {
                        List<Long> var30 = var39.get(BlockPos.asLong(var24 + var27, var25 + var28, var26 + var29));
                        if (var30 != null) {
                           for (long var32 : var30) {
                              if (!var8.contains(var32)
                                 && Math.abs(BlockPos.unpackLongX(var32) - var21) <= 6
                                 && Math.abs(BlockPos.unpackLongY(var32) - var22) <= 6
                                 && Math.abs(BlockPos.unpackLongZ(var32) - var23) <= 6) {
                                 var8.add(var32);
                                 var18.add(var32);
                              }
                           }
                        }
                     }
                  }
               }

               if (var17.size() > 4000) {
                  break;
               }
            }

            HashMap<Block, Integer> var44 = new HashMap<>();
            HashMap<String, Integer> var20 = new HashMap<>();
            int var45 = Integer.MAX_VALUE;
            int var46 = Integer.MAX_VALUE;
            int var47 = Integer.MAX_VALUE;
            int var48 = Integer.MIN_VALUE;
            int var49 = Integer.MIN_VALUE;
            int var50 = Integer.MIN_VALUE;

            for (long var53 : var17) {
               Block var55 = (Block)var4.get(var53);
               var44.merge(var55, 1, Integer::sum);
               var20.merge(var55.getName().getString(), 1, Integer::sum);
               var45 = Math.min(var45, BlockPos.unpackLongX(var53));
               var48 = Math.max(var48, BlockPos.unpackLongX(var53));
               var46 = Math.min(var46, BlockPos.unpackLongY(var53));
               var49 = Math.max(var49, BlockPos.unpackLongY(var53));
               var47 = Math.min(var47, BlockPos.unpackLongZ(var53));
               var50 = Math.max(var50, BlockPos.unpackLongZ(var53));
            }

            BlockPos var52 = new BlockPos((var45 + var48) / 2, (var46 + var49) / 2, (var47 + var50) / 2);
            var7.add(new long[]{var52.asLong(), var17.size()});
            if (meetsClusterThresholds(var44, (Map)this.thresholdsSupplier.get())) {
               long var54 = BlockPos.asLong(var52.getX() >> 4, var52.getY() >> 4, var52.getZ() >> 4);
               if (this.reportedClusterChunkKeys.add(var54)) {
                  String var56 = detectGriefSigns(var1, var4, var45, var46, var47, var48, var49, var50);
                  if (isOpenToTunnelBfs(var1, var17, var45, var46, var47, var48, var49, var50, var2, var3)) {
                     var56 = var56.isEmpty() ? "open to a tunnel" : var56 + ", open to a tunnel";
                  }

                  ArrayList<Entry<String, Integer>> var57 = new ArrayList<>(var20.entrySet());
                  var57.sort(BaseClusterScanner::compareEntriesByCountDesc);
                  StringBuilder var58 = new StringBuilder();

                  for (int var33 = 0; var33 < Math.min(6, var57.size()); var33++) {
                     if (var33 > 0) {
                        var58.append(", ");
                     }

                     var58.append(((Entry)var57.get(var33)).getValue()).append("x ").append((String)((Entry)var57.get(var33)).getKey());
                  }

                  if (var57.size() > 6) {
                     var58.append(", +").append(var57.size() - 6).append(" more kinds");
                  }

                  var6.add(new DetectedBase(var52, var58.toString(), !var56.isEmpty(), var56, var17.size()));
               }
            }
         }
      }

      this.detectedClustersSummary = var7;
      return var6;
   }

   private static boolean isOpenToTunnelBfs(
      ClientWorld var0, List<Long> var1, int var2, int var3, int var4, int var5, int var6, int var7, LongPredicate var8, LongPredicate var9
   ) {
      if (var8 == null) {
         return false;
      } else {
         LongOpenHashSet var11 = new LongOpenHashSet();
         LongArrayFIFOQueue var12 = new LongArrayFIFOQueue();
         Mutable var13 = new Mutable();

         for (long var15 : var1) {
            for (Direction var20 : Direction.values()) {
               long var21 = BlockPos.offset(var15, var20);
               if (!var11.contains(var21) && isPassableAir(var0, var13.set(var21), var21, var9)) {
                  var11.add(var21);
                  var12.enqueue(var21);
               }
            }
         }

         while (!var12.isEmpty() && var11.size() < 6000) {
            long var28 = var12.dequeueLong();
            if (var8.test(var28)) {
               return true;
            }

            int var16 = BlockPos.unpackLongX(var28);
            int var29 = BlockPos.unpackLongY(var28);
            int var30 = BlockPos.unpackLongZ(var28);

            for (Direction var22 : Direction.values()) {
               int var23 = var16 + var22.getOffsetX();
               int var24 = var29 + var22.getOffsetY();
               int var25 = var30 + var22.getOffsetZ();
               if (var23 >= var2 - 24 && var23 <= var5 + 24 && var24 >= var3 - 24 && var24 <= var6 + 24 && var25 >= var4 - 24 && var25 <= var7 + 24) {
                  long var26 = BlockPos.asLong(var23, var24, var25);
                  if (!var11.contains(var26) && isPassableAir(var0, var13.set(var23, var24, var25), var26, var9)) {
                     var11.add(var26);
                     var12.enqueue(var26);
                  }
               }
            }
         }

         return false;
      }
   }

   private static boolean isPassableAir(ClientWorld var0, Mutable var1, long var2, LongPredicate var4) {
      if (!var0.isChunkLoaded(var1)) {
         return false;
      } else {
         BlockState var5 = var0.getBlockState(var1);
         return !(!var5.getCollisionShape(var0, var1).isEmpty() || !var5.getFluidState().isEmpty() || var4 != null && var4.test(var2));
      }
   }

   private static String detectGriefSigns(ClientWorld var0, Map<Long, Block> var1, int var2, int var3, int var4, int var5, int var6, int var7) {
      int var9 = 0;
      int var10 = 0;

      for (Entry<Long, Block> var12 : var1.entrySet()) {
         long var13 = (Long)var12.getKey();
         int var15 = BlockPos.unpackLongX(var13);
         int var16 = BlockPos.unpackLongY(var13);
         int var17 = BlockPos.unpackLongZ(var13);
         if (var15 >= var2 - 8 && var15 <= var5 + 8 && var16 >= var3 - 8 && var16 <= var6 + 8 && var17 >= var4 - 8 && var17 <= var7 + 8) {
            if (var12.getValue() == Blocks.TNT) {
               var9++;
            }

            if (var12.getValue() == Blocks.OBSIDIAN) {
               byte var18 = 1;

               for (Direction var22 : Direction.values()) {
                  if (var0.getBlockState(BlockPos.fromLong(var13).offset(var22)).isOf(Blocks.OBSIDIAN)) {
                     var18 = 0;
                     break;
                  }
               }

               if (var18 != 0) {
                  var10++;
               }
            }
         }
      }

      int var27 = var0.getNonSpectatingEntities(EndCrystalEntity.class, new Box(var2 - 8, var3 - 8, var4 - 8, var5 + 8 + 1, var6 + 8 + 1, var7 + 8 + 1)).size();
      ArrayList var28 = new ArrayList();
      if (var10 > 0) {
         var28.add(var10 + " single obsidian");
      }

      if (var9 > 0) {
         var28.add(var9 + " TNT");
      }

      if (var27 > 0) {
         String var25 = var27 == 1 ? "" : "s";
         var28.add(var27 + " end crystal" + var25);
      }

      return String.join(", ", var28);
   }

   static String formatBaseAlert(DetectedBase var0) {
      Spot var1 = DonutRegions.at(var0.at().getX(), var0.at().getZ());
      String var10000;
      if (var1 == null) {
         var10000 = "";
      } else {
         var10000 = DonutRegions.NAMES[var1.region()];
         int var3 = var1.cell() + 1;
         String var4 = var10000;
         var10000 = " (" + var4 + " " + var3 + ")";
      }

      String var2 = var10000;
      int var13 = var0.at().getX();
      int var10001 = var0.at().getY();
      int var10002 = var0.at().getZ();
      String var10004 = var0.labels();
      String var10005;
      if (var0.griefed()) {
         String var5 = var0.griefSigns();
         var10005 = ". Looks griefed: " + var5;
      } else {
         var10005 = "";
      }

      String var6 = var10005;
      String var7 = var10004;
      int var9 = var10002;
      int var10 = var10001;
      int var11 = var13;
      return "Base at " + var11 + " " + var10 + " " + var9 + var2 + ": " + var7 + var6;
   }

   static void appendBaseJsonl(DetectedBase var0) {
      try {
         Path var1 = FabricLoader.getInstance().getConfigDir().resolve("petey-paid").resolve("tunnelfly-bases.jsonl");
         Files.createDirectories(var1.getParent());
         String var2 = String.format(
            Locale.ROOT,
            "{\"t\":%d,\"x\":%d,\"y\":%d,\"z\":%d,\"blocks\":%d,\"griefed\":%b,\"what\":\"%s\",\"grief\":\"%s\"}%n",
            System.currentTimeMillis(),
            var0.at().getX(),
            var0.at().getY(),
            var0.at().getZ(),
            var0.blocks(),
            var0.griefed(),
            escapeJson(var0.labels()),
            escapeJson(var0.griefSigns())
         );
         Files.writeString(var1, var2, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      } catch (IOException var3) {
      }
   }

   void sendWebhook(String var1, String var2) {
      String var3 = var1 == null ? "" : var1.trim();
      if (var3.startsWith("https://discord.com/api/webhooks/") || var3.startsWith("https://discordapp.com/api/webhooks/")) {
         String var6 = escapeJson(var2);
         String var4 = "{\"content\":\"" + var6 + "\",\"username\":\"TunnelFly\"}";
         HttpRequest var5 = HttpRequest.newBuilder(URI.create(var3))
            .timeout(Duration.ofSeconds(10L))
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString(var4, StandardCharsets.UTF_8))
            .build();
         this.httpClient.sendAsync(var5, BodyHandlers.discarding());
      }
   }

   private static String escapeJson(String var0) {
      StringBuilder var1 = new StringBuilder();

      for (char var5 : var0.toCharArray()) {
         switch (var5) {
            case '\n':
               var1.append("\\n");
               break;
            case '"':
               var1.append("\\\"");
               break;
            case '\\':
               var1.append("\\\\");
               break;
            default:
               if (var5 < ' ') {
                  var1.append(String.format(Locale.ROOT, "\\u%04x", Integer.valueOf(var5)));
               } else {
                  var1.append(var5);
               }
         }
      }

      return var1.toString();
   }

   private static int compareEntriesByCountDesc(Entry<String, Integer> var0, Entry<String, Integer> var1) {
      return var1.getValue() - var0.getValue();
   }

   private static List<Long> newLongList(long var0) {
      return new ArrayList<>();
   }

   private static boolean isStaleTrackedBlock(ClientWorld var0, Mutable var1, it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry var2) {
      return (var0.getBlockState(var1.set(var2.getLongKey())).getBlock() != var2.getValue());
   }
}
