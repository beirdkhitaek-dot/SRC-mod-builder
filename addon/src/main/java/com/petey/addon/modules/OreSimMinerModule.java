package com.petey.addon.modules;

import com.petey.addon.PeteyAddon;
import com.petey.core.chat.ModuleChat;
import com.petey.core.esp.BlockLayer;
import com.petey.core.esp.EspStyle;
import com.petey.core.event.EventHandler;
import com.petey.core.event.impl.Render3DEvent;
import com.petey.core.module.ClientModule;
import com.petey.core.module.ModuleRegistry;
import com.petey.core.module.setting.BooleanSetting;
import com.petey.core.module.setting.ModeSetting;
import com.petey.core.module.setting.NumberSetting;
import com.petey.core.module.setting.StringSetting;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.LongPredicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OreSimMinerModule extends ClientModule {
   private static final Logger LOGGER = LoggerFactory.getLogger("Petey+");
   private final BooleanSetting[] oreEnabledSettings = new BooleanSetting[((String[])OreSimMinerEngine.ORE_NAMES).length];
   private final BooleanSetting[] deepslateOreSettings = new BooleanSetting[((String[])OreSimMinerEngine.ORE_NAMES).length];
   private final ModeSetting digPatternSetting = (ModeSetting)this.addSetting(
      "pickaxe", new ModeSetting("Dig Pattern", "Shard", new String[]{"Normal", "Shard"})
   );
   private final NumberSetting rangeChunksSetting = (NumberSetting)this.addSetting("range", new NumberSetting("Range (chunks)", 4.0F, 2.0F, 8.0F).step(1.0F));
   private final StringSetting worldSeedSetting = (StringSetting)this.addSetting("seed", new StringSetting("World Seed", "6608149111735331168"));
   private final BooleanSetting showOresSetting = (BooleanSetting)this.addSetting("show-ores", new BooleanSetting("Show Ores", false));
   static final int[] ORE_COLORS = new int[]{-11866663, -11713, -2576493, -50384, -12882689, -13703573, -2067635, -10855846};
   private final EspStyle oreEspStyle = EspStyle.fixedOres();
   private final BlockLayer espBlockLayer = new BlockLayer(new OreLayerPalette(this), OreSimMinerModule::currentDimensionKey);
   private final Long2IntOpenHashMap oreKindByPos = new Long2IntOpenHashMap();
   private final LongOpenHashSet renderedOrePositions = new LongOpenHashSet();
   private int tickCounter;
   private volatile OreSimMinerEngine oreSimEngine;
   private volatile String engineBuildError;
   private volatile boolean engineBuilding;
   private long lastSeed = Long.MIN_VALUE;
   private int lastBottomY;
   private int lastWorldHeight;
   private final Long2ObjectOpenHashMap chunkOreCache = new Long2ObjectOpenHashMap();
   private final LongOpenHashSet minedOrSkippedOres = new LongOpenHashSet();
   private boolean startedTunnelFly;
   private boolean statusReported;
   int oresMinedCount;
   private static final Set ORE_DROP_ITEMS = Set.of(
      Items.DIAMOND, Items.RAW_GOLD, Items.RAW_IRON, Items.REDSTONE, Items.LAPIS_LAZULI, Items.EMERALD, Items.RAW_COPPER, Items.COAL
   );

   public OreSimMinerModule() {
      super(
         "peteys-oresim-miner",
         "Petey's OreSim Miner",
         "Mines the ores you pick, found with OreSim (the world seed): goes to the nearest one the quickest way, digs it, and on to the next. No elytra. Uses TunnelFly's digging. Inventory full: /sell. A player near: /rtp. Only 175,000+ blocks out on X or Z, where OreSim is right. Made by Petey.",
         PeteyAddon.CATEGORY
      );

      for (int var1 = 0; var1 < ((BooleanSetting[])this.oreEnabledSettings).length; var1++) {
         String var2 = OreSimMinerEngine.ORE_NAMES[var1];
         String var3 = Character.toUpperCase(var2.charAt(0)) + var2.substring(1);
         this.oreEnabledSettings[var1] = (BooleanSetting)this.addSetting("ore-" + var2, new BooleanSetting(var3, var1 == 0));
         this.oreEnabledSettings[var1].onChange(this::clearCaches);
         this.deepslateOreSettings[var1] = (BooleanSetting)this.addSetting("ore-" + var2 + "-deepslate", new BooleanSetting("Deepslate " + var3, var1 == 0));
         this.deepslateOreSettings[var1].onChange(this::clearCaches);
      }

      this.worldSeedSetting.onChange(this::clearCaches);
      ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
   }

   boolean isShardPattern() {
      return this.digPatternSetting.is("Shard");
   }

   static boolean isInValidOreSimRange(ClientPlayerEntity var0) {
      return !(!(Math.abs(var0.getX()) >= 175000.0) && !(Math.abs(var0.getZ()) >= 175000.0));
   }

   protected void onEnable() {
      MinecraftClient var1 = MinecraftClient.getInstance();
      ClientPlayerEntity var2 = var1.player;
      if (var2 != null && var1.world != null) {
         boolean var3 = false;

         for (BooleanSetting var7 : this.oreEnabledSettings) {
            var3 |= var7.get();
         }

         if (!var3) {
            ModuleChat.send(this, ModuleChat.body().danger("Pick at least one ore first."));
            this.requestDisable();
         } else if (!isInValidOreSimRange(var2)) {
            ModuleChat.send(this, ModuleChat.body().danger("OreSim is only right 175,000+ blocks out on X or Z. Go out there first."));
            this.requestDisable();
         } else {
            this.oresMinedCount = 0;
            this.statusReported = false;
            this.ensureOreSimEngine(var1.world);
            ClientModule var8 = ModuleRegistry.resolve("peteys-tunnelfly");
            TunnelFlyModule.activeOreSimMiner = this;
            if (var8 != null) {
               if (var8.isEnabled()) {
                  var8.setEnabled(false);
               }

               this.startedTunnelFly = true;
               var8.setEnabled(true);
            }
         }
      } else {
         this.requestDisable();
      }
   }

   protected void onDisable() {
      if (TunnelFlyModule.activeOreSimMiner == this) {
         TunnelFlyModule.activeOreSimMiner = null;
      }

      ClientModule var1 = ModuleRegistry.resolve("peteys-tunnelfly");
      if (this.startedTunnelFly && var1 != null && var1.isEnabled()) {
         var1.setEnabled(false);
      }

      this.startedTunnelFly = false;
      if (this.oresMinedCount > 0) {
         LOGGER.info("[Petey's OreSim Miner] {} ore blocks mined", this.oresMinedCount);
      }
   }

   void onTunnelFlyStopped() {
      this.startedTunnelFly = false;
      if (this.isEnabled()) {
         this.requestDisable();
      }
   }

   private void clearCaches() {
      this.chunkOreCache.clear();
      this.minedOrSkippedOres.clear();
      this.oreKindByPos.clear();
      this.renderedOrePositions.clear();
      this.espBlockLayer.clear();
   }

   private void ensureOreSimEngine(ClientWorld var1) {
      long var2 = parseWorldSeed(this.worldSeedSetting.get());
      int var4 = var1.getBottomY();
      int var5 = var1.getHeight();
      if (this.oreSimEngine == null || this.lastSeed != var2 || this.lastBottomY != var4 || this.lastWorldHeight != var5) {
         if (!this.engineBuilding) {
            this.oreSimEngine = null;
            this.engineBuildError = null;
            this.clearCaches();
            this.lastSeed = var2;
            this.lastBottomY = var4;
            this.lastWorldHeight = var5;
            this.engineBuilding = true;
            Thread var6 = new Thread(() -> this.buildEngineAsync(var2, var4, var5), "petey-oresim-miner");
            var6.setDaemon(true);
            var6.start();
         }
      }
   }

   private static long parseWorldSeed(String var0) {
      String var1 = var0 == null ? "" : var0.trim();

      try {
         return Long.parseLong(var1);
      } catch (NumberFormatException var3) {
         return var1.isEmpty() ? 0L : var1.hashCode();
      }
   }

   private void onClientTick(MinecraftClient var1) {
      if (++this.tickCounter % 10 == 0) {
         this.refreshEspLayer();
      }

      if (this.isEnabled() && var1.player != null && var1.world != null) {
         OreSimMinerEngine var2 = this.oreSimEngine;
         if (var2 == null) {
            if (!this.engineBuilding && this.engineBuildError == null) {
               this.ensureOreSimEngine(var1.world);
            }
         } else {
            ClientWorld var3 = var1.world;
            ClientPlayerEntity var4 = var1.player;
            int var5 = this.rangeChunksSetting.getInt();
            int var6 = var4.getBlockX() >> 4;
            int var7 = var4.getBlockZ() >> 4;
            int var8 = 0;

            for (int var9 = 0; var9 <= var5 && var8 < 2; var9++) {
               for (int var10 = -var9; var10 <= var9 && var8 < 2; var10++) {
                  for (int var11 = -var9; var11 <= var9 && var8 < 2; var11++) {
                     if (Math.max(Math.abs(var10), Math.abs(var11)) == var9) {
                        int var12 = var6 + var10;
                        int var13 = var7 + var11;
                        long var14 = ChunkPos.toLong(var12, var13);
                        if (!this.chunkOreCache.containsKey(var14) && areNeighborChunksLoaded(var3, var12, var13)) {
                           this.simulateAndCacheChunk(var2, var3, var12, var13, var14);
                           var8++;
                        }
                     }
                  }
               }
            }

            if (this.chunkOreCache.size() > 4096) {
               this.chunkOreCache.keySet().removeIf(k -> isChunkOutOfRange(var6, var5, var7, k));
            }
         }
      }
   }

   private static boolean areNeighborChunksLoaded(ClientWorld var0, int var1, int var2) {
      for (int var3 = -1; var3 <= 1; var3++) {
         for (int var4 = -1; var4 <= 1; var4++) {
            if (var0.getChunkManager().getWorldChunk(var1 + var3, var2 + var4) == null) {
               return false;
            }
         }
      }

      return true;
   }

   private void simulateAndCacheChunk(OreSimMinerEngine var1, ClientWorld var2, int var3, int var4, long var5) {
      try {
         List<SimulatedOre> var7 = var1.simulateChunkOres(new ClientWorldOreContext(var2, var1), var3, var4);
         long[] var8 = new long[var7.size()];
         int var9 = 0;

         for (SimulatedOre var11 : var7) {
            if ((isDeepslateOre(var2, var11.pos()) ? this.deepslateOreSettings : this.oreEnabledSettings)[var11.kind()].get()) {
               var8[var9++] = var11.pos();
               this.oreKindByPos.put(var11.pos(), var11.kind());
            }
         }

         this.chunkOreCache.put(var5, Arrays.copyOf(var8, var9));
      } catch (RuntimeException var12) {
         LOGGER.warn("[Petey's OreSim Miner] chunk {} {} failed", new Object[]{var3, var4, var12});
         this.chunkOreCache.put(var5, new long[0]);
      }
   }

   private static boolean isDeepslateOre(ClientWorld var0, long var1) {
      int var3 = BlockPos.unpackLongY(var1);
      if (var3 < 0) {
         return true;
      } else {
         return (boolean)(var3 > 8 ? 0 : Registries.BLOCK.getId(var0.getBlockState(BlockPos.fromLong(var1)).getBlock()).getPath().contains("deepslate"));
      }
   }

   private void refreshEspLayer() {
      if (this.showOresSetting.get() && this.isEnabled()) {
         LongOpenHashSet var1 = new LongOpenHashSet();
         ObjectIterator var2 = this.chunkOreCache.values().iterator();

         while (var2.hasNext()) {
            long[] var3 = (long[])var2.next();

            for (long var7 : var3) {
               if (!this.minedOrSkippedOres.contains(var7)) {
                  var1.add(var7);
               }
            }
         }

         LongIterator var9 = this.renderedOrePositions.iterator();

         while (var9.hasNext()) {
            long var11 = var9.nextLong();
            if (!var1.contains(var11)) {
               this.espBlockLayer.remove(var11);
               var9.remove();
            }
         }

         LongIterator var10 = var1.iterator();

         while (var10.hasNext()) {
            long var12 = var10.nextLong();
            if (this.renderedOrePositions.add(var12)) {
               this.espBlockLayer.put(var12, this.oreKindByPos.getOrDefault(var12, 0));
            }
         }
      } else {
         if (!this.renderedOrePositions.isEmpty()) {
            this.renderedOrePositions.clear();
            this.espBlockLayer.clear();
         }
      }
   }

   @EventHandler
   public void onRender3D(Render3DEvent var1) {
      if (this.showOresSetting.get() && !this.renderedOrePositions.isEmpty()) {
         this.espBlockLayer.render(var1, this.oreEspStyle);
      }
   }

   boolean isOreSimReady() {
      return (this.oreSimEngine != null);
   }

   String getOreSimStatusText() {
      String var10000;
      if (this.engineBuildError != null) {
         String var1 = this.engineBuildError;
         var10000 = "OreSim could not be built: " + var1;
      } else {
         var10000 = "OreSim is starting";
      }

      return var10000;
   }

   BlockPos findNearestOre(ClientWorld var1, ClientPlayerEntity var2, LongPredicate var3) {
      int var4 = var2.getBlockX();
      int var5 = var2.getBlockY();
      int var6 = var2.getBlockZ();
      long var7 = Long.MIN_VALUE;
      double var9 = Double.MAX_VALUE;
      Mutable var11 = new Mutable();
      ObjectIterator var12 = this.chunkOreCache.values().iterator();

      while (var12.hasNext()) {
         long[] var13 = (long[])var12.next();

         for (long var17 : var13) {
            if (!this.minedOrSkippedOres.contains(var17) && !var3.test(var17)) {
               int var19 = BlockPos.unpackLongX(var17);
               int var20 = BlockPos.unpackLongY(var17);
               int var21 = BlockPos.unpackLongZ(var17);
               double var22 = Math.abs(var19 - var4) + Math.abs(var21 - var6) + 3.0 * Math.abs(var20 - var5);
               if (!(var22 >= var9)) {
                  if (!this.isOreValidAndHidden(var1, var11.set(var19, var20, var21))) {
                     this.minedOrSkippedOres.add(var17);
                  } else {
                     var7 = var17;
                     var9 = var22;
                  }
               }
            }
         }
      }

      return var7 == Long.MIN_VALUE ? null : BlockPos.fromLong(var7);
   }

   boolean isOreValidAndHidden(ClientWorld var1, BlockPos var2) {
      if (var1.getChunkManager().getWorldChunk(var2.getX() >> 4, var2.getZ() >> 4) == null) {
         return true;
      } else {
         BlockState var3 = var1.getBlockState(var2);
         if (var3.isAir()) {
            return false;
         } else if (isOreBlock(var3)) {
            return true;
         } else {
            for (Direction var7 : Direction.values()) {
               BlockState var8 = var1.getBlockState(var2.offset(var7));
               if (var8.isAir() || !var8.getFluidState().isEmpty()) {
                  return false;
               }
            }

            return true;
         }
      }
   }

   void markOreMined(long var1) {
      if (this.minedOrSkippedOres.add(var1)) {
         this.oresMinedCount++;
      }
   }

   private static boolean isOreBlock(BlockState var0) {
      String var1 = Registries.BLOCK.getId(var0.getBlock()).getPath();
      return var1.endsWith("_ore");
   }

   static boolean isOreDropOrBlockItem(ItemStack var0) {
      if (ORE_DROP_ITEMS.contains(var0.getItem())) {
         return true;
      } else {
         return (var0.getItem() instanceof BlockItem var1 && isOreBlock(var1.getBlock().getDefaultState()));
      }
   }

   private static boolean isChunkOutOfRange(int var0, int var1, int var2, long var3) {
      return !(Math.abs(ChunkPos.getPackedX(var3) - var0) <= var1 + 2 && Math.abs(ChunkPos.getPackedZ(var3) - var2) <= var1 + 2);
   }

   private void buildEngineAsync(long var1, int var3, int var4) {
      try {
         this.oreSimEngine = new OreSimMinerEngine(var1, var3, var4);
      } catch (Throwable var9) {
         this.engineBuildError = var9.toString();
         LOGGER.warn("[Petey's OreSim Miner] OreSim could not be built", var9);
      } finally {
         this.engineBuilding = false;
      }
   }

   private static Object currentDimensionKey() {
      return MinecraftClient.getInstance().world == null ? null : MinecraftClient.getInstance().world.getRegistryKey();
   }
}
