package tc.magiccraft.client.entity;

import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.AnimationState;
import tc.magiccraft.TcMagic;

/** Keyframed model of the Umbral Archmage boss. */
public final class UmbralArchmageModel extends EntityModel<UmbralArchmageModel.State> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(TcMagic.id("umbral_archmage"), "main");

    private final KeyframeAnimation floatAnimation;
    private final KeyframeAnimation castAnimation;
    private final KeyframeAnimation channelAnimation;
    private final KeyframeAnimation stunnedAnimation;
    private final KeyframeAnimation deathAnimation;

    public UmbralArchmageModel(ModelPart root) {
        super(root);
        this.floatAnimation = UmbralArchmageAnimation.FLOAT.bake(root);
        this.castAnimation = UmbralArchmageAnimation.CAST.bake(root);
        this.channelAnimation = UmbralArchmageAnimation.CHANNEL.bake(root);
        this.stunnedAnimation = UmbralArchmageAnimation.STUNNED.bake(root);
        this.deathAnimation = UmbralArchmageAnimation.DEATH.bake(root);
    }

    public static LayerDefinition createBodyLayer() {
        return UmbralArchmageGeometry.createBodyLayer();
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        if (state.deathAnimationState.isStarted()) {
            deathAnimation.apply(state.deathAnimationState, state.ageInTicks);
            return;
        }
        floatAnimation.apply(state.floatAnimationState, state.ageInTicks);
        castAnimation.apply(state.castAnimationState, state.ageInTicks);
        channelAnimation.apply(state.channelAnimationState, state.ageInTicks);
        stunnedAnimation.apply(state.stunnedAnimationState, state.ageInTicks);
    }

    public static final class State extends LivingEntityRenderState {
        public String shieldElement = "";
        public final AnimationState floatAnimationState = new AnimationState();
        public final AnimationState castAnimationState = new AnimationState();
        public final AnimationState channelAnimationState = new AnimationState();
        public final AnimationState stunnedAnimationState = new AnimationState();
        public final AnimationState deathAnimationState = new AnimationState();
    }
}
