package tc.magiccraft.client.entity;

import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;
import tc.magiccraft.TcMagic;

/** Keyframed model of the Dementor using cutout rendering for tattered robe hems. */
public final class DementorModel extends EntityModel<DementorModel.State> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(TcMagic.id("dementor"), "main");

    private final KeyframeAnimation floatAnimation;
    private final KeyframeAnimation drainAnimation;
    private final KeyframeAnimation hurtAnimation;

    public DementorModel(ModelPart root) {
        super(root);
        this.floatAnimation = DementorAnimation.FLOAT.bake(root);
        this.drainAnimation = DementorAnimation.DRAIN.bake(root);
        this.hurtAnimation = DementorAnimation.HURT.bake(root);
    }

    public static LayerDefinition createBodyLayer() {
        return DementorGeometry.createBodyLayer();
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        floatAnimation.apply(state.floatAnimationState, state.ageInTicks);
        drainAnimation.apply(state.drainAnimationState, state.ageInTicks);
        hurtAnimation.apply(state.hurtAnimationState, state.ageInTicks);
    }

    public static final class State extends LivingEntityRenderState {
        public final AnimationState floatAnimationState = new AnimationState();
        public final AnimationState drainAnimationState = new AnimationState();
        public final AnimationState hurtAnimationState = new AnimationState();
    }
}
