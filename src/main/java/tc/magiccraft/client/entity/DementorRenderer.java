package tc.magiccraft.client.entity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.creature.DementorEntity;

public final class DementorRenderer extends MobRenderer<DementorEntity, DementorModel.State, DementorModel> {
    private static final Identifier TEXTURE = TcMagic.id("textures/entity/dementor.png");

    public DementorRenderer(EntityRendererProvider.Context context) {
        super(context, new DementorModel(context.bakeLayer(DementorModel.LAYER_LOCATION)), 0.45F);
    }

    @Override
    public Identifier getTextureLocation(DementorModel.State state) {
        return TEXTURE;
    }

    @Override
    public DementorModel.State createRenderState() {
        return new DementorModel.State();
    }

    @Override
    public void extractRenderState(DementorEntity entity, DementorModel.State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.floatAnimationState.copyFrom(entity.floatAnimationState);
        state.drainAnimationState.copyFrom(entity.drainAnimationState);
        state.hurtAnimationState.copyFrom(entity.hurtAnimationState);
    }
}
