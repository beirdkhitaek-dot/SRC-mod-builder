package com.pvpranked;

import com.mojang.serialization.Codec;
import com.pvpranked.enchantments.*;
import com.pvpranked.entity.WindChargeEntity;
import com.pvpranked.item.MaceItem;
import com.pvpranked.item.WindChargeItem;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(FaithfulMace.MODID)
public class FaithfulMace {
    public static final String MODID = "faithfulmace";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);
    public static final int MACE_SMASH_WORLD_EVENT_ID = 2013;
    public static final ResourceKey<DamageType> MACE_SMASH = ResourceKey.create(Registries.DAMAGE_TYPE, id("mace_smash"));

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, MODID);
    private static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, MODID);

    public static final RegistryObject<Item> MACE = ITEMS.register("mace",
            () -> new MaceItem(new Item.Properties().rarity(Rarity.EPIC).durability(500)));
    public static final RegistryObject<Item> WIND_CHARGE_ITEM = ITEMS.register("wind_charge",
            () -> new WindChargeItem(new Item.Properties()));

    public static final RegistryObject<EntityType<WindChargeEntity>> WIND_CHARGE = ENTITIES.register("wind_charge",
            () -> EntityType.Builder.<WindChargeEntity>of(WindChargeEntity::new, MobCategory.MISC)
                    .sized(0.3125F, 0.3125F).clientTrackingRange(4).updateInterval(10).build("wind_charge"));

    public static final RegistryObject<SoundEvent> SMASH_AIR = sound("item.mace.smash_air");
    public static final RegistryObject<SoundEvent> SMASH_GROUND = sound("item.mace.smash_ground");
    public static final RegistryObject<SoundEvent> SMASH_GROUND_HEAVY = sound("item.mace.smash_ground_heavy");
    public static final RegistryObject<SoundEvent> WIND_CHARGE_THROW = sound("entity.wind_charge.throw");
    public static final RegistryObject<SoundEvent> WIND_BURST_SOUND = sound("entity.wind_charge.wind_burst");

    public static final RegistryObject<SimpleParticleType> GUST = PARTICLES.register("gust", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> GUST_EMITTER_SMALL = PARTICLES.register("gust_emitter_small", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> GUST_EMITTER_LARGE = PARTICLES.register("gust_emitter_large", () -> new SimpleParticleType(true));
    @SuppressWarnings("deprecation")
    public static final RegistryObject<ParticleType<BlockParticleOption>> DUST_PILLAR = PARTICLES.register("dust_pillar",
            () -> new ParticleType<BlockParticleOption>(false, BlockParticleOption.DESERIALIZER) {
                @Override
                public Codec<BlockParticleOption> codec() {
                    return BlockParticleOption.codec(this);
                }
            });

    public static final RegistryObject<Enchantment> DENSITY = ENCHANTMENTS.register("density", DensityEnchantment::new);
    public static final RegistryObject<Enchantment> BREACH = ENCHANTMENTS.register("breach", BreachEnchantment::new);
    public static final RegistryObject<Enchantment> WIND_BURST = ENCHANTMENTS.register("wind_burst", WindBurstEnchantment::new);

    public FaithfulMace() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        ENCHANTMENTS.register(bus);
        bus.addListener(this::addCreative);
        Network.register();
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT || event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(MACE);
            event.accept(WIND_CHARGE_ITEM);
        }
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }
}
