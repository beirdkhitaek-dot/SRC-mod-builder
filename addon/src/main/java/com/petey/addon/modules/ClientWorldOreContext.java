package com.petey.addon.modules;

import java.util.HashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.Heightmap.Type;

final class ClientWorldOreContext implements OreWorldAccess {
   private final ClientWorld world;
   private final OreSimMinerEngine engine;
   private final Mutable mutablePos = new Mutable();
   private final HashMap<RegistryKey<?>, String> biomeKeyCache = new HashMap<>();

   ClientWorldOreContext(ClientWorld var1, OreSimMinerEngine var2) {
      this.world = var1;
      this.engine = var2;
   }

   @Override
   public BlockState getBlockState(int x, int y, int z, long seed) {
      return this.world.getBlockState(this.mutablePos.set(x, y, z));
   }

   @Override
   public int getTopY(int x, int z, long seed) {
      return this.world.getTopY(Type.WORLD_SURFACE_WG, x, z);
   }

   @Override
   public String getBiomeId(int x, int y, int z, long seed) {
      return this.world.getBiome(this.mutablePos.set(x, y, z)).getKey()
         .map(k -> this.biomeKeyCache.computeIfAbsent(k, ClientWorldOreContext::keyToString))
         .orElse("minecraft:plains");
   }

   private static String keyToString(RegistryKey var0) {
      return var0.getValue().toString();
   }
}
