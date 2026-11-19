package tc.magiccraft.client.entity;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Part tree exported by Blockbench from art/entity/troll.bbmodel; regenerate with art/blockbench/build.py. */
final class TrollGeometry {
    private TrollGeometry() {
    }

    static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition whole = partdefinition.addOrReplaceChild("whole", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        PartDefinition body = whole.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-9.0F, -28.0F, -5.0F, 18.0F, 16.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -18.0F, 0.0F));

        body.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(0, 26).addBox(-10.0F, -6.0F, -6.0F, 20.0F, 12.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -6.0F, 0.0F));

        body.addOrReplaceChild("loincloth", CubeListBuilder.create().texOffs(98, 50).addBox(-7.0F, -1.0F, -7.0F, 14.0F, 8.0F, 1.0F, new CubeDeformation(0.0F))
        .texOffs(98, 50).mirror().addBox(-7.0F, -1.0F, 6.0F, 14.0F, 8.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(34, 50).addBox(-4.0F, -8.0F, -5.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -28.0F, -1.0F));

        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(66, 50).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 3.0F, 8.0F, new CubeDeformation(0.0F))
        .texOffs(112, 0).addBox(-3.0F, -2.0F, -4.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
        .texOffs(112, 0).mirror().addBox(2.0F, -2.0F, -4.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(0.0F, -1.0F, -3.0F));

        PartDefinition left_upper_arm = body.addOrReplaceChild("left_upper_arm", CubeListBuilder.create().texOffs(88, 0).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 13.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(-12.0F, -25.0F, 0.0F));

        left_upper_arm.addOrReplaceChild("left_forearm", CubeListBuilder.create().texOffs(64, 26).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 13.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 13.0F, 0.0F));

        PartDefinition right_upper_arm = body.addOrReplaceChild("right_upper_arm", CubeListBuilder.create().texOffs(88, 0).mirror().addBox(-3.0F, 0.0F, -3.0F, 6.0F, 13.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(12.0F, -25.0F, 0.0F));

        PartDefinition right_forearm = right_upper_arm.addOrReplaceChild("right_forearm", CubeListBuilder.create().texOffs(64, 26).mirror().addBox(-3.0F, 0.0F, -3.0F, 6.0F, 13.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(0.0F, 13.0F, 0.0F));

        right_forearm.addOrReplaceChild("club", CubeListBuilder.create().texOffs(88, 26).addBox(-1.5F, -2.0F, -14.0F, 3.0F, 3.0F, 14.0F, new CubeDeformation(0.0F))
        .texOffs(0, 50).addBox(-3.0F, -3.5F, -25.0F, 6.0F, 6.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 11.0F, -3.0F));

        whole.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(56, 0).addBox(-4.0F, 0.0F, -4.0F, 8.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, -18.0F, 0.0F));

        whole.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(56, 0).mirror().addBox(-4.0F, 0.0F, -4.0F, 8.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(5.0F, -18.0F, 0.0F));



        return LayerDefinition.create(meshdefinition, 128, 128);
    }
}
