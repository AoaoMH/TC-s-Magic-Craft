package tc.magiccraft.client.entity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.creature.NifflerEntity;

public final class NifflerRenderer extends MobRenderer<NifflerEntity, NifflerModel.State, NifflerModel> {
    private static final Identifier TEXTURE = TcMagic.id("textures/entity/niffler.png");

    public NifflerRenderer(EntityRendererProvider.Context context) {
        super(context, new NifflerModel(context.bakeLayer(NifflerModel.LAYER_LOCATION)), 0.35F);
    }

    @Override
    public Identifier getTextureLocation(NifflerModel.State state) {
        return TEXTURE;
    }

    @Override
    public NifflerModel.State createRenderState() {
        return new NifflerModel.State();
    }

    @Override
    public void extractRenderState(NifflerEntity entity, NifflerModel.State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.digAnimationState.copyFrom(entity.digAnimationState);
        state.liftedAnimationState.copyFrom(entity.liftedAnimationState);
    }
}
