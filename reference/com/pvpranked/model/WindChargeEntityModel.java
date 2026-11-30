package com.pvpranked.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pvpranked.entity.ModEntities;
import com.pvpranked.entity.WindChargeEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendereregistry.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class WindChargeEntityModel extends EntityModel<WindChargeEntity> {
   private static final int field_48704 = 16;
   private final ModelPart bone;
   private final ModelPart windCharge;
   private final ModelPart wind;
   public static final ModelLayerLocation WIND_CHARGE_MODEL_LAYER = new ModelLayerLocation(new ResourceLocation("faithfulmace", "wind_charge"), "main");

   public static void initModel() {
      EntityRendererRegistry.INSTANCE.register(ModEntities.WIND_CHARGE, WindChargeEntityRenderer::new);
      EntityModelLayerRegistry.registerModelLayer(WIND_CHARGE_MODEL_LAYER, WindChargeEntityModel::getTexturedModelData);
   }

   public WindChargeEntityModel(ModelPart modelPart) {
      super(RenderType::entityTranslucent);
      this.bone = modelPart.getChild("bone");
      this.wind = this.bone.getChild("wind");
      this.windCharge = this.bone.getChild("wind_charge");
   }

   public static LayerDefinition getTexturedModelData() {
      MeshDefinition modelData = new MeshDefinition();
      PartDefinition modelPartData = modelData.getRoot();
      PartDefinition modelPartData2 = modelPartData.addOrReplaceChild("bone", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      modelPartData2.addOrReplaceChild(
         "wind",
         CubeListBuilder.create()
            .texOffs(15, 20)
            .addBox(-4.0F, -1.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(0, 9)
            .addBox(-3.0F, -2.0F, -3.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.7854F, 0.0F)
      );
      modelPartData2.addOrReplaceChild(
         "wind_charge",
         CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(modelData, 64, 32);
   }

   public void setAngles(WindChargeEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
      this.windCharge.yRot = -animationProgress * 16.0F * (float) (Math.PI / 180.0);
      this.wind.yRot = animationProgress * 16.0F * (float) (Math.PI / 180.0);
   }

   public void renderToBuffer(PoseStack matrices, VertexConsumer vertices, int light, int overlay, float red, float green, float blue, float alpha) {
      this.windCharge.render(matrices, vertices, light, overlay);
      this.wind.render(matrices, vertices, light, overlay);
   }
}
