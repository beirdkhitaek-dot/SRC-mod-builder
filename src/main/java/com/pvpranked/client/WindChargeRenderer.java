package com.pvpranked.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pvpranked.FaithfulMace;
import com.pvpranked.entity.WindChargeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class WindChargeRenderer extends EntityRenderer<WindChargeEntity> {
    private static final ResourceLocation TEXTURE = FaithfulMace.id("textures/entity/projectiles/wind_charge.png");
    private final WindChargeModel model;

    public WindChargeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new WindChargeModel(context.bakeLayer(WindChargeModel.LAYER));
    }

    @Override
    public ResourceLocation getTextureLocation(WindChargeEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(WindChargeEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        this.model.setupAnim(entity, 0, 0, entity.tickCount + partial, 0, 0);
        this.model.renderToBuffer(pose, buffer, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        super.render(entity, yaw, partial, pose, buffers, light);
    }
}
