package com.pvpranked.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pvpranked.FaithfulMace;
import com.pvpranked.entity.WindChargeEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;

public class WindChargeModel extends EntityModel<WindChargeEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(FaithfulMace.id("wind_charge"), "main");
    private final ModelPart charge;
    private final ModelPart wind;

    public WindChargeModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        ModelPart bone = root.getChild("bone");
        this.wind = bone.getChild("wind");
        this.charge = bone.getChild("wind_charge");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition bone = mesh.getRoot().addOrReplaceChild("bone", CubeListBuilder.create(), PartPose.ZERO);
        bone.addOrReplaceChild("wind", CubeListBuilder.create()
                        .texOffs(15, 20).addBox(-4.0F, -1.0F, -4.0F, 8.0F, 2.0F, 8.0F)
                        .texOffs(0, 9).addBox(-3.0F, -2.0F, -3.0F, 6.0F, 4.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.7854F, 0.0F));
        bone.addOrReplaceChild("wind_charge", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(WindChargeEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        this.charge.yRot = -age * 16.0F * (float) (Math.PI / 180.0);
        this.wind.yRot = age * 16.0F * (float) (Math.PI / 180.0);
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        this.charge.render(pose, buffer, light, overlay);
        this.wind.render(pose, buffer, light, overlay);
    }
}
