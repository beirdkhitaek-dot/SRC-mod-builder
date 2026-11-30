package com.pvpranked;

import com.pvpranked.enchantments.MaceEnchants;
import com.pvpranked.entity.AbstractWindChargeEntity;
import com.pvpranked.entity.ModEntities;
import com.pvpranked.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.models.model.ModelTemplate;
import net.minecraft.data.models.model.ModelTemplates;
import net.minecraft.data.models.model.TextureSlot;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FaithfulMace implements ModInitializer {
   public static final List<BiPredicate<AbstractWindChargeEntity, BlockState>> ALL_CONDITIONS_THAT_CAN_MAKE_WIND_CHARGE_DESPAWN_ON_BLOCK_IMPACT = new ArrayList<>();
   public static final String MODID = "faithfulmace";
   public static final Logger MOGGER = LoggerFactory.getLogger("faithfulmace");
   public static final ResourceKey<DamageType> MACE_SMASH = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("faithfulmace", "mace_smash"));
   public static final ResourceKey<DamageType> WIND_CHARGE = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("faithfulmace", "wind_charge"));
   public static final ResourceLocation ITEM_MACE_SMASH_AIR = ResourceLocation.tryBuild("faithfulmace", "item.mace.smash_air");
   public static final ResourceLocation ITEM_MACE_SMASH_GROUND = ResourceLocation.tryBuild("faithfulmace", "item.mace.smash_ground");
   public static final ResourceLocation ITEM_MACE_SMASH_GROUND_HEAVY = ResourceLocation.tryBuild("faithfulmace", "item.mace.smash_ground_heavy");
   public static final ResourceLocation ENTITY_WIND_CHARGE_THROW = ResourceLocation.tryBuild("faithfulmace", "entity.wind_charge.throw");
   public static final ResourceLocation ENTITY_WIND_CHARGE_WIND_BURST = ResourceLocation.tryBuild("faithfulmace", "entity.wind_charge.wind_burst");
   public static SoundEvent ITEM_MACE_SMASH_AIR_SOUND_EVENT = SoundEvent.createVariableRangeEvent(ITEM_MACE_SMASH_AIR);
   public static SoundEvent ITEM_MACE_SMASH_GROUND_SOUND_EVENT = SoundEvent.createVariableRangeEvent(ITEM_MACE_SMASH_GROUND);
   public static SoundEvent ITEM_MACE_SMASH_GROUND_HEAVY_SOUND_EVENT = SoundEvent.createVariableRangeEvent(ITEM_MACE_SMASH_GROUND_HEAVY);
   public static final SoundEvent ENTITY_WIND_CHARGE_THROW_SOUND_EVENT = SoundEvent.createVariableRangeEvent(ENTITY_WIND_CHARGE_THROW);
   public static final SoundEvent ENTITY_WIND_CHARGE_WIND_BURST_SOUND_EVENT = SoundEvent.createVariableRangeEvent(ENTITY_WIND_CHARGE_WIND_BURST);
   public static final int MACE_SMASH_WORLD_EVENT_ID = 2013;
   public static final ParticleType<BlockParticleOption> DUST_PILLAR = ParticleTypes.register(
      "dust_pillar", false, BlockParticleOption.DESERIALIZER, BlockParticleOption::codec
   );
   public static final ModelTemplate HANDHELD_MACE = ModelTemplates.createItem("handheld_mace", new TextureSlot[]{TextureSlot.LAYER0});
   public static final SimpleParticleType GUST_EMITTER_SMALL = FabricParticleTypes.simple(true);
   public static final SimpleParticleType GUST_EMITTER_LARGE = FabricParticleTypes.simple(true);
   public static final SimpleParticleType GUST = FabricParticleTypes.simple(true);
   public static final ResourceLocation EXPLOSION_WIND_CHARGE_S2C_PACKET_ID = new ResourceLocation("faithfulmace", "wind_charge_explosion_s2c_packet");

   public static boolean superfluousLogging() {
      return false;
   }

   public void onInitialize() {
      MOGGER.info("Wassup Fabric world - Faithful mace crew");
      ModItems.initialize();
      ModEntities.initialize();
      Registry.register(BuiltInRegistries.SOUND_EVENT, ITEM_MACE_SMASH_AIR, ITEM_MACE_SMASH_AIR_SOUND_EVENT);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ITEM_MACE_SMASH_GROUND, ITEM_MACE_SMASH_GROUND_SOUND_EVENT);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ITEM_MACE_SMASH_GROUND_HEAVY, ITEM_MACE_SMASH_GROUND_HEAVY_SOUND_EVENT);
      Registry.register(BuiltInRegistries.PARTICLE_TYPE, new ResourceLocation("faithfulmace", "gust_emitter_small"), GUST_EMITTER_SMALL);
      Registry.register(BuiltInRegistries.PARTICLE_TYPE, new ResourceLocation("faithfulmace", "gust_emitter_large"), GUST_EMITTER_LARGE);
      Registry.register(BuiltInRegistries.PARTICLE_TYPE, new ResourceLocation("faithfulmace", "gust"), GUST);
      MaceEnchants.initialize();
   }

   public static DamageSource getMaceSmashDamageSource(Level world) {
      return new DamageSource(world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(MACE_SMASH));
   }
}
