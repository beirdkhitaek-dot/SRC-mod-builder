package com.pvpranked.entity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class ModEntities {
   public static final EntityType<WindChargeEntity> WIND_CHARGE = (EntityType<WindChargeEntity>)Registry.register(
      BuiltInRegistries.ENTITY_TYPE,
      ResourceLocation.tryBuild("faithfulmace", "wind_charge"),
      FabricEntityTypeBuilder.create(MobCategory.MISC, WindChargeEntity::new)
         .dimensions(new EntityDimensions(0.3125F, 0.3125F, true))
         .trackRangeBlocks(4)
         .trackedUpdateRate(10)
         .build()
   );

   public static void initialize() {
   }
}
