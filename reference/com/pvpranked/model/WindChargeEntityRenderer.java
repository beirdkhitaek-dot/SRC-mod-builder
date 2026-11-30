package com.pvpranked.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pvpranked.entity.AbstractWindChargeEntity;
import com.pvpranked.entity.WindChargeEntity;
import com.pvpranked.shader.FaithfulMaceShaders;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class WindChargeEntityRenderer extends EntityRenderer<AbstractWindChargeEntity> {
   private static final ResourceLocation TEXTURE = new ResourceLocation("faithfulmace", "textures/entity/projectiles/wind_charge.png");
   private final WindChargeEntityModel model;

   public WindChargeEntityRenderer(Context context) {
      super(context);
      this.model = new WindChargeEntityModel(context.bakeLayer(WindChargeEntityModel.WIND_CHARGE_MODEL_LAYER));
   }

   public ResourceLocation getTexture(AbstractWindChargeEntity entity) {
      return TEXTURE;
   }

   public void render(AbstractWindChargeEntity entity, float yaw, float tickDelta, PoseStack matrices, MultiBufferSource vertexConsumers, int light) {
      VertexConsumer vertexConsumer = vertexConsumers.getBuffer(
         FaithfulMaceShaders.getBreezeWindRenderLayer(TEXTURE, this.getXOffset((float)entity.tickCount) % 1.0F, 0.0F)
      );
      float doesntMatterNotUsed = 0.0F;
      this.model
         .setAngles(
            (WindChargeEntity)entity, doesntMatterNotUsed, doesntMatterNotUsed, (float)entity.tickCount + tickDelta, doesntMatterNotUsed, doesntMatterNotUsed
         );
      this.model.renderToBuffer(matrices, vertexConsumer, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
      super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
   }

   protected float getXOffset(float tickDelta) {
      return tickDelta * 0.03F;
   }
}
