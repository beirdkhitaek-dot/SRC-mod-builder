package com.pvpranked;

import com.pvpranked.entity.ModEntities;
import com.pvpranked.model.WindChargeEntityModel;
import com.pvpranked.model.WindChargeEntityRenderer;
import com.pvpranked.packet.WindChargeExplosionReader;
import com.pvpranked.packet.WindChargeExplosionS2CPacket;
import com.pvpranked.particle.GustParticle;
import com.pvpranked.shader.FaithfulMaceShaders;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.server.RunningOnDifferentThreadException;

@Environment(EnvType.CLIENT)
public class FaithfulMaceClient implements ClientModInitializer {
   public void onInitializeClient() {
      FaithfulMaceShaders.registerShaders();
      WindChargeExplosionReader.reader = new ClientWindChargeExplosionReader();
      EntityRendererRegistry.register(ModEntities.WIND_CHARGE, WindChargeEntityRenderer::new);
      WindChargeEntityModel.initModel();
      ParticleFactoryRegistry.getInstance().register(FaithfulMace.GUST, GustParticle.Factory::new);
      ClientPlayNetworking.registerGlobalReceiver(FaithfulMace.EXPLOSION_WIND_CHARGE_S2C_PACKET_ID, (client, handler, buf, responseSender) -> {
         try {
            WindChargeExplosionS2CPacket.read(buf).apply(handler);
         } catch (RunningOnDifferentThreadException var5) {
         } catch (Exception var6) {
            FaithfulMace.MOGGER.error("Exception caught reading custom explosion packet!", var6);
         }
      });
   }
}
