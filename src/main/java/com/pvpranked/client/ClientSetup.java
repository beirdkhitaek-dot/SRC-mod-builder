package com.pvpranked.client;

import com.pvpranked.FaithfulMace;
import com.pvpranked.particle.DustPillarParticle;
import com.pvpranked.particle.GustEmitterParticle;
import com.pvpranked.particle.GustParticle;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FaithfulMace.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FaithfulMace.WIND_CHARGE.get(), WindChargeRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WindChargeModel.LAYER, WindChargeModel::createLayer);
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FaithfulMace.GUST.get(), GustParticle.Factory::new);
        event.registerSpecial(FaithfulMace.DUST_PILLAR.get(), new DustPillarParticle.DustPillarFactory());
        event.registerSpecial(FaithfulMace.GUST_EMITTER_SMALL.get(), new GustEmitterParticle.Factory(1.0, 3, 2));
        event.registerSpecial(FaithfulMace.GUST_EMITTER_LARGE.get(), new GustEmitterParticle.Factory(3.0, 7, 0));
    }
}
