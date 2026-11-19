package tc.magiccraft.client.entity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.creature.TrollEntity;

public final class TrollRenderer extends MobRenderer<TrollEntity, TrollModel.State, TrollModel> {
    private static final Identifier TEXTURE = TcMagic.id("textures/entity/troll.png");

    public TrollRenderer(EntityRendererProvider.Context context) {
        super(context, new TrollModel(context.bakeLayer(TrollModel.LAYER_LOCATION)), 1.1F);
    }

    @Override
    public Identifier getTextureLocation(TrollModel.State state) {
        return TEXTURE;
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    @Override
    public TrollModel.State createRenderState() {
        return new TrollModel.State();
    }

    @Override
    public void extractRenderState(TrollEntity entity, TrollModel.State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.hasClub = entity.hasClub();
        state.swingAnimationState.copyFrom(entity.swingAnimationState);
        state.slamWindupAnimationState.copyFrom(entity.slamWindupAnimationState);
        state.slamAnimationState.copyFrom(entity.slamAnimationState);
        state.throwAnimationState.copyFrom(entity.throwAnimationState);
        state.stunnedAnimationState.copyFrom(entity.stunnedAnimationState);
        state.deathAnimationState.copyFrom(entity.deathAnimationState);
    }
}
