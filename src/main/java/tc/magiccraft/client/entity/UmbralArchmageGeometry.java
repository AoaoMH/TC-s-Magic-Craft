package tc.magiccraft.client.entity;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Part tree exported by Blockbench from art/entity/umbral_archmage.bbmodel; regenerate with art/blockbench/build.py. */
final class UmbralArchmageGeometry {
    private UmbralArchmageGeometry() {
    }

    static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition whole = partdefinition.addOrReplaceChild("whole", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        PartDefinition body = whole.addOrReplaceChild("body", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -12.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -12.0F, 0.0F));

        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
        .texOffs(32, 41).addBox(-3.0F, -3.0F, 2.0F, 6.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
        .texOffs(0, 51).addBox(-3.0F, -10.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -12.0F, 0.0F));

        body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(38, 30).addBox(-2.0F, -2.0F, -3.0F, 4.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
        .texOffs(0, 16).addBox(-2.0F, 1.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-6.0F, -10.0F, 0.0F));

        body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(38, 30).mirror().addBox(-2.0F, -2.0F, -3.0F, 4.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false)
        .texOffs(0, 16).mirror().addBox(-2.0F, 1.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false)
        .texOffs(56, 0).addBox(-0.5F, 4.0F, -4.5F, 1.0F, 14.0F, 1.0F, new CubeDeformation(0.0F))
        .texOffs(56, 0).mirror().addBox(-0.5F, -10.0F, -4.5F, 1.0F, 14.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
        .texOffs(48, 41).addBox(-2.5F, -15.0F, -4.5F, 5.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(6.0F, -10.0F, 0.0F));

        PartDefinition skirt_upper = body.addOrReplaceChild("skirt_upper", CubeListBuilder.create().texOffs(0, 41).addBox(-5.0F, 0.0F, -3.0F, 10.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition skirt_mid = skirt_upper.addOrReplaceChild("skirt_mid", CubeListBuilder.create().texOffs(0, 30).addBox(-6.0F, 0.0F, -3.5F, 12.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.0F, 0.0F));

        skirt_mid.addOrReplaceChild("skirt_lower", CubeListBuilder.create().texOffs(16, 16).addBox(-7.0F, 0.0F, -4.0F, 14.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.0F, 0.0F));

        PartDefinition shards = whole.addOrReplaceChild("shards", CubeListBuilder.create().texOffs(58, 30).addBox(-10.0F, -4.0F, -0.5F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -18.0F, 0.0F));

        shards.addOrReplaceChild("shard_c_r1", CubeListBuilder.create().texOffs(58, 30).mirror().addBox(-1.0F, -1.5F, -0.5F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(5.0F, -5.5F, -7.0F, 0.0F, 1.0472F, 0.0F));

        shards.addOrReplaceChild("shard_b_r1", CubeListBuilder.create().texOffs(58, 30).mirror().addBox(-1.0F, -1.5F, -0.5F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(5.0F, 1.5F, 7.0F, 0.0F, -1.0472F, 0.0F));



        return LayerDefinition.create(meshdefinition, 64, 64);
    }
}
