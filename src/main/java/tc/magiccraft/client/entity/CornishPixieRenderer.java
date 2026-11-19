package tc.magiccraft.client.entity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.creature.CornishPixieEntity;

public final class CornishPixieRenderer
        extends MobRenderer<CornishPixieEntity, CornishPixieModel.State, CornishPixieModel> {
    private static final Identifier TEXTURE = TcMagic.id("textures/entity/cornish_pixie.png");

    public CornishPixieRenderer(EntityRendererProvider.Context context) {
        super(context, new CornishPixieModel(context.bakeLayer(CornishPixieModel.LAYER_LOCATION)), 0.25F);
    }

    @Override
    public Identifier getTextureLocation(CornishPixieModel.State state) {
        return TEXTURE;
    }

    @Override
    public CornishPixieModel.State createRenderState() {
        return new CornishPixieModel.State();
    }

    @Override
    public void extractRenderState(CornishPixieEntity entity, CornishPixieModel.State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.flyAnimationState.copyFrom(entity.flyAnimationState);
        state.attackAnimationState.copyFrom(entity.attackAnimationState);
        state.hurtAnimationState.copyFrom(entity.hurtAnimationState);
    }
}
