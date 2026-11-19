package tc.magiccraft.client.entity;

import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;
import tc.magiccraft.TcMagic;

/** Keyframed model of the Niffler driven by {@link NifflerGeometry} and {@link NifflerAnimation}. */
public final class NifflerModel extends EntityModel<NifflerModel.State> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(TcMagic.id("niffler"), "main");

    private final KeyframeAnimation walkAnimation;
    private final KeyframeAnimation digAnimation;
    private final KeyframeAnimation liftedAnimation;

    public NifflerModel(ModelPart root) {
        super(root);
        this.walkAnimation = NifflerAnimation.WALK.bake(root);
        this.digAnimation = NifflerAnimation.DIG.bake(root);
        this.liftedAnimation = NifflerAnimation.LIFTED.bake(root);
    }

    public static LayerDefinition createBodyLayer() {
        return NifflerGeometry.createBodyLayer();
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        if (!state.digAnimationState.isStarted() && !state.liftedAnimationState.isStarted()) {
            walkAnimation.applyWalk(state.walkAnimationPos, state.walkAnimationSpeed, 2.5F, 1.0F);
        }
        digAnimation.apply(state.digAnimationState, state.ageInTicks);
        liftedAnimation.apply(state.liftedAnimationState, state.ageInTicks);
    }

    public static final class State extends LivingEntityRenderState {
        public final AnimationState digAnimationState = new AnimationState();
        public final AnimationState liftedAnimationState = new AnimationState();
    }
}
