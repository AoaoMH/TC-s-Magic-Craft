package tc.magiccraft.client.entity;

import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.AnimationState;
import tc.magiccraft.TcMagic;

/** Keyframed model of the Cornish Pixie with translucent wing rendering. */
public final class CornishPixieModel extends EntityModel<CornishPixieModel.State> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(TcMagic.id("cornish_pixie"), "main");

    private final KeyframeAnimation flyAnimation;
    private final KeyframeAnimation attackAnimation;
    private final KeyframeAnimation hurtAnimation;

    public CornishPixieModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.flyAnimation = CornishPixieAnimation.FLY.bake(root);
        this.attackAnimation = CornishPixieAnimation.ATTACK.bake(root);
        this.hurtAnimation = CornishPixieAnimation.HURT.bake(root);
    }

    public static LayerDefinition createBodyLayer() {
        return CornishPixieGeometry.createBodyLayer();
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        flyAnimation.apply(state.flyAnimationState, state.ageInTicks);
        attackAnimation.apply(state.attackAnimationState, state.ageInTicks);
        hurtAnimation.apply(state.hurtAnimationState, state.ageInTicks);
    }

    public static final class State extends LivingEntityRenderState {
        public final AnimationState flyAnimationState = new AnimationState();
        public final AnimationState attackAnimationState = new AnimationState();
        public final AnimationState hurtAnimationState = new AnimationState();
    }
}
