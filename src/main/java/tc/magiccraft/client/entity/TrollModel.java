package tc.magiccraft.client.entity;

import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;
import tc.magiccraft.TcMagic;

/** Keyframed model of the Troll boss with an independent club part hidden while disarmed. */
public final class TrollModel extends EntityModel<TrollModel.State> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(TcMagic.id("troll"), "main");

    private final ModelPart club;
    private final KeyframeAnimation walkAnimation;
    private final KeyframeAnimation swingAnimation;
    private final KeyframeAnimation slamWindupAnimation;
    private final KeyframeAnimation slamAnimation;
    private final KeyframeAnimation throwAnimation;
    private final KeyframeAnimation stunnedAnimation;
    private final KeyframeAnimation deathAnimation;

    public TrollModel(ModelPart root) {
        super(root);
        this.club = root.getChild("whole")
                .getChild("body")
                .getChild("right_upper_arm")
                .getChild("right_forearm")
                .getChild("club");
        this.walkAnimation = TrollAnimation.WALK.bake(root);
        this.swingAnimation = TrollAnimation.SWING.bake(root);
        this.slamWindupAnimation = TrollAnimation.SLAM_WINDUP.bake(root);
        this.slamAnimation = TrollAnimation.SLAM.bake(root);
        this.throwAnimation = TrollAnimation.THROW.bake(root);
        this.stunnedAnimation = TrollAnimation.STUNNED.bake(root);
        this.deathAnimation = TrollAnimation.DEATH.bake(root);
    }

    public static LayerDefinition createBodyLayer() {
        return TrollGeometry.createBodyLayer();
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        club.visible = state.hasClub;
        if (state.deathAnimationState.isStarted()) {
            deathAnimation.apply(state.deathAnimationState, state.ageInTicks);
            return;
        }
        if (state.stunnedAnimationState.isStarted()) {
            stunnedAnimation.apply(state.stunnedAnimationState, state.ageInTicks);
            return;
        }
        boolean acting = state.swingAnimationState.isStarted()
                || state.slamWindupAnimationState.isStarted()
                || state.slamAnimationState.isStarted()
                || state.throwAnimationState.isStarted();
        if (!acting) {
            walkAnimation.applyWalk(state.walkAnimationPos, state.walkAnimationSpeed, 2.0F, 1.0F);
        }
        swingAnimation.apply(state.swingAnimationState, state.ageInTicks);
        slamWindupAnimation.apply(state.slamWindupAnimationState, state.ageInTicks);
        slamAnimation.apply(state.slamAnimationState, state.ageInTicks);
        throwAnimation.apply(state.throwAnimationState, state.ageInTicks);
    }

    public static final class State extends LivingEntityRenderState {
        public boolean hasClub = true;
        public final AnimationState swingAnimationState = new AnimationState();
        public final AnimationState slamWindupAnimationState = new AnimationState();
        public final AnimationState slamAnimationState = new AnimationState();
        public final AnimationState throwAnimationState = new AnimationState();
        public final AnimationState stunnedAnimationState = new AnimationState();
        public final AnimationState deathAnimationState = new AnimationState();
    }
}
