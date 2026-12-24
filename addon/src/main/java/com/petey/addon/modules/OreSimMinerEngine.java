package com.petey.addon.modules;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntry.Reference;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.biome.source.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.biome.source.util.MultiNoiseUtil.MultiNoiseSampler;
import net.minecraft.world.gen.HeightContext;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.OreFeature;
import net.minecraft.world.gen.feature.OreFeatureConfig;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.feature.OreFeatureConfig.Target;
import net.minecraft.world.gen.feature.util.PlacedFeatureIndexer;
import net.minecraft.world.gen.feature.util.PlacedFeatureIndexer.IndexedFeatures;
import net.minecraft.world.gen.heightprovider.HeightProvider;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.placementmodifier.BiomePlacementModifier;
import net.minecraft.world.gen.placementmodifier.CountPlacementModifier;
import net.minecraft.world.gen.placementmodifier.HeightRangePlacementModifier;
import net.minecraft.world.gen.placementmodifier.PlacementModifier;
import net.minecraft.world.gen.placementmodifier.RarityFilterPlacementModifier;
import net.minecraft.world.gen.placementmodifier.SquarePlacementModifier;

final class OreSimMinerEngine {
   static final String[] ORE_NAMES = new String[]{"diamond", "gold", "iron", "redstone", "lapis", "emerald", "copper", "coal"};
   final long worldSeed;
   final List<OreFeatureEntry> oreFeatures = new ArrayList<>();
   final Map biomeGenerationSettingsById = new HashMap();
   final HeightContext heightContext;
   final BlockState stoneState;
   final BlockState deepslateState;
   final BlockState airState;
   final Map oreReplacementCache = new IdentityHashMap();
   final int minY;
   final int maxY;
   final MultiNoiseBiomeSource biomeSource;
   final MultiNoiseSampler multiNoiseSampler;

   OreSimMinerEngine(long var1, int var3, int var4) {
      this.worldSeed = var1;
      this.minY = var3;
      this.maxY = var3 + var4;
      this.stoneState = getDefaultBlockState("stone");
      this.deepslateState = getDefaultBlockState("deepslate");
      this.airState = getDefaultBlockState("air");
      WrapperLookup var5 = BuiltinRegistries.createWrapperLookup();
      Reference var6 = var5.getOrThrow(RegistryKeys.CHUNK_GENERATOR_SETTINGS).getOrThrow(ChunkGeneratorSettings.OVERWORLD);
      MultiNoiseBiomeSource var7 = MultiNoiseBiomeSource.create(
         var5.getOrThrow(RegistryKeys.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)
      );
      NoiseChunkGenerator var8 = new NoiseChunkGenerator(var7, var6);
      this.heightContext = new HeightContext(var8, HeightLimitView.create(var3, var4));
      this.biomeSource = var7;
      this.multiNoiseSampler = NoiseConfig.create((ChunkGeneratorSettings)var6.value(), var5.getOrThrow(RegistryKeys.NOISE_PARAMETERS), var1)
         .getMultiNoiseSampler();
      var5.getOrThrow(RegistryKeys.BIOME).streamEntries().forEach(this::registerBiomeSettings);
      List var9 = List.copyOf(var7.getBiomes());
      List var10 = PlacedFeatureIndexer.collectIndexedFeatures(var9, OreSimMinerEngine::getBiomeFeatures, true);
      if (var10.size() > 6) {
         List var11 = ((IndexedFeatures)var10.get(6)).features();

         for (int var12 = 0; var12 < var11.size(); var12++) {
            PlacedFeature var13 = (PlacedFeature)var11.get(var12);
            ConfiguredFeature var14 = (ConfiguredFeature)var13.feature().value();
            if (var14.feature() instanceof OreFeature && var14.config() instanceof OreFeatureConfig var15) {
               int var18 = resolveOreIndex(var15);
               PlacementStep[] var17 = compilePlacementModifiers(var13.placementModifiers());
               if (var18 >= 0 && var17 != null) {
                  this.oreFeatures.add(new OreFeatureEntry(var12, var13, var15, var17, var18));
               }
            }
         }
      }
   }

   private static BlockState getDefaultBlockState(String var0) {
      return ((Block)Registries.BLOCK.get(Identifier.ofVanilla(var0))).getDefaultState();
   }

   static String getBlockPath(BlockState var0) {
      return Registries.BLOCK.getId(var0.getBlock()).getPath();
   }

   private static int resolveOreIndex(OreFeatureConfig var0) {
      for (Target var2 : var0.targets) {
         String var3 = getBlockPath(var2.state);
         if (var3.endsWith("_ore")) {
            String var4 = var3.substring(0, var3.length() - 4);
            if (var4.startsWith("deepslate_")) {
               var4 = var4.substring(10);
            }

            for (int var5 = 0; var5 < ((String[])ORE_NAMES).length; var5++) {
               if (ORE_NAMES[var5].equals(var4)) {
                  return var5;
               }
            }
         }
      }

      return -1;
   }

   private static PlacementStep[] compilePlacementModifiers(List var0) {
      PlacementStep[] var1 = new PlacementStep[var0.size()];

      for (int var2 = 0; var2 < var1.length; var2++) {
         PlacementModifier var3 = (PlacementModifier)var0.get(var2);
         if (var3 instanceof CountPlacementModifier) {
            var1[var2] = new PlacementStep(PlacementModifierType.COUNT, (IntProvider)readFieldByType(var3, IntProvider.class), 0, null);
         } else if (var3 instanceof RarityFilterPlacementModifier) {
            var1[var2] = new PlacementStep(PlacementModifierType.RARITY, null, (Integer)readFieldByType(var3, int.class), null);
         } else if (var3 instanceof SquarePlacementModifier) {
            var1[var2] = new PlacementStep(PlacementModifierType.SQUARE, null, 0, null);
         } else if (var3 instanceof HeightRangePlacementModifier) {
            var1[var2] = new PlacementStep(PlacementModifierType.HEIGHT, null, 0, (HeightProvider)readFieldByType(var3, HeightProvider.class));
         } else {
            if (!(var3 instanceof BiomePlacementModifier)) {
               return null;
            }

            var1[var2] = new PlacementStep(PlacementModifierType.BIOME, null, 0, null);
         }
      }

      return var1;
   }

   private static Object readFieldByType(Object var0, Class var1) {
      try {
         for (Field var5 : var0.getClass().getDeclaredFields()) {
            if (!Modifier.isStatic(var5.getModifiers()) && var1.isAssignableFrom(var5.getType())) {
               var5.setAccessible(true);
               return var5.get(var0);
            }
         }

         String var10002 = var1.getSimpleName();
         String var6 = var0.getClass().getName();
         String var7 = var10002;
         throw new NoSuchFieldException(var7 + " in " + var6);
      } catch (ReflectiveOperationException e) {
         throw new RuntimeException(e);
      }
   }

   List simulateChunkOres(OreWorldAccess var1, int var2, int var3) {
      ChunkOreSimulator var4 = new ChunkOreSimulator(this, var1);
      ChunkRandom var5 = new ChunkRandom(new Xoroshiro128PlusPlusRandom(0L));
      int var6 = var2 << 4;
      int var7 = var3 << 4;
      long var8 = var5.setPopulationSeed(this.worldSeed, var6, var7);

      for (OreFeatureEntry var11 : this.oreFeatures) {
         var5.setDecoratorSeed(var8, var11.index(), 6);
         var4.applyPlacementModifiers(var11, 0, var6, this.minY, var7, var5);
      }

      return var4.foundOres;
   }

   private static String formatRegistryKey(RegistryKey var0) {
      return var0.getValue().toString();
   }

   private static List getBiomeFeatures(RegistryEntry var0) {
      return ((Biome)var0.value()).getGenerationSettings().getFeatures();
   }

   private void registerBiomeSettings(Reference var1) {
      this.biomeGenerationSettingsById.put(var1.registryKey().getValue().toString(), ((Biome)var1.value()).getGenerationSettings());
   }
}
