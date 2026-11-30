package com.pvpranked.shader;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.RenderStateShard.OffsetTexturingStateShard;
import net.minecraft.client.renderer.RenderStateShard.ShaderStateShard;
import net.minecraft.client.renderer.RenderStateShard.TextureStateShard;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class FaithfulMaceShaders {
   private static final ResourceLocation RENDER_TYPE_BREEZE_WIND_IDENTIFIER = new ResourceLocation("faithfulmace:rendertype_breeze_wind");
   private static ShaderInstance RENDERTYPE_BREEZE_WIND = null;
   public static final ShaderStateShard BREEZE_WIND_PROGRAM = new ShaderStateShard(FaithfulMaceShaders::getBreezeWind);

   public static void registerShaders() {
      CoreShaderRegistrationCallback.EVENT
         .register(
            (CoreShaderRegistrationCallback)context -> context.register(
                  RENDER_TYPE_BREEZE_WIND_IDENTIFIER, DefaultVertexFormat.NEW_ENTITY, program -> RENDERTYPE_BREEZE_WIND = program
               )
         );
   }

   public static ShaderInstance getBreezeWind() {
      return RENDERTYPE_BREEZE_WIND;
   }

   public static RenderType getBreezeWindRenderLayer(ResourceLocation texture, float x, float y) {
      return RenderType.create(
         "breeze_wind",
         DefaultVertexFormat.NEW_ENTITY,
         Mode.QUADS,
         1536,
         false,
         true,
         CompositeState.builder()
            .setShaderState(BREEZE_WIND_PROGRAM)
            .setTextureState(new TextureStateShard(texture, false, false))
            .setTexturingState(new OffsetTexturingStateShard(x, y))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setOverlayState(RenderStateShard.NO_OVERLAY)
            .createCompositeState(false)
      );
   }
}
