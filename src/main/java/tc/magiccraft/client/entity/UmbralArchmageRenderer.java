package tc.magiccraft.client.entity;

import java.util.Map;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.creature.UmbralArchmageEntity;

/** Switches texture variant by active elemental shield so the orbiting shards match the element color. */
public final class UmbralArchmageRenderer
        extends MobRenderer<UmbralArchmageEntity, UmbralArchmageModel.State, UmbralArchmageModel> {
    private static final Identifier BASE_TEXTURE = TcMagic.id("textures/entity/umbral_archmage.png");
    private static final Map<String, Identifier> SHIELD_TEXTURES = Map.of(
            "fire", TcMagic.id("textures/entity/umbral_archmage_fire.png"),
            "ice", TcMagic.id("textures/entity/umbral_archmage_ice.png"),
            "lightning", TcMagic.id("textures/entity/umbral_archmage_lightning.png"),
            "arcane", TcMagic.id("textures/entity/umbral_archmage_arcane.png"));

    public UmbralArchmageRenderer(EntityRendererProvider.Context context) {
        super(context, new UmbralArchmageModel(context.bakeLayer(UmbralArchmageModel.LAYER_LOCATION)), 0.45F);
    }

    @Override
    public Identifier getTextureLocation(UmbralArchmageModel.State state) {
        return SHIELD_TEXTURES.getOrDefault(state.shieldElement, BASE_TEXTURE);
    }

    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    @Override
    public UmbralArchmageModel.State createRenderState() {
        return new UmbralArchmageModel.State();
    }

    @Override
    public void extractRenderState(UmbralArchmageEntity entity, UmbralArchmageModel.State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.shieldElement = entity.syncedShieldElementId();
        state.floatAnimationState.copyFrom(entity.floatAnimationState);
        state.castAnimationState.copyFrom(entity.castAnimationState);
        state.channelAnimationState.copyFrom(entity.channelAnimationState);
        state.stunnedAnimationState.copyFrom(entity.stunnedAnimationState);
        state.deathAnimationState.copyFrom(entity.deathAnimationState);
    }
}
