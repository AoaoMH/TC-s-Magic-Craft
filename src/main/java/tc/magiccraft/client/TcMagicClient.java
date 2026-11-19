package tc.magiccraft.client;

import java.util.List;

import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import tc.magiccraft.TcMagic;
import tc.magiccraft.client.entity.CornishPixieModel;
import tc.magiccraft.client.entity.CornishPixieRenderer;
import tc.magiccraft.client.entity.DementorModel;
import tc.magiccraft.client.entity.DementorRenderer;
import tc.magiccraft.client.entity.NifflerModel;
import tc.magiccraft.client.entity.NifflerRenderer;
import tc.magiccraft.client.entity.TrollModel;
import tc.magiccraft.client.entity.TrollRenderer;
import tc.magiccraft.client.entity.UmbralArchmageModel;
import tc.magiccraft.client.entity.UmbralArchmageRenderer;
import tc.magiccraft.client.gui.SpellHotbarHud;
import tc.magiccraft.content.wizarding.WizardingEntities;
import tc.magiccraft.core.MagicBlocks;
import tc.magiccraft.core.MagicEntities;
import tc.magiccraft.core.MagicParticles;
import tc.magiccraft.core.network.ActiveSpellPayload;
import tc.magiccraft.core.network.OreSensePayload;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.network.SyncConfigPayload;
import tc.magiccraft.core.network.SyncSpellTalentsPayload;

@Mod(value = TcMagic.MODID, dist = Dist.CLIENT)
public final class TcMagicClient {
    private static final int CONJURED_STONE_TINT = 0xFF9EB4CC;

    public TcMagicClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerEntityRenderer(MagicEntities.SPELL_BOLT.get(), NoopRenderer::new);
            event.registerEntityRenderer(MagicEntities.MAGIC_DECOY.get(), NoopRenderer::new);
            event.registerEntityRenderer(WizardingEntities.SCREAMING_MANDRAKE.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(WizardingEntities.BOSS_PROJECTILE.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(WizardingEntities.CORNISH_PIXIE.get(), CornishPixieRenderer::new);
            event.registerEntityRenderer(WizardingEntities.NIFFLER.get(), NifflerRenderer::new);
            event.registerEntityRenderer(WizardingEntities.DEMENTOR.get(), DementorRenderer::new);
            event.registerEntityRenderer(WizardingEntities.TROLL.get(), TrollRenderer::new);
            event.registerEntityRenderer(WizardingEntities.UMBRAL_ARCHMAGE.get(), UmbralArchmageRenderer::new);
        });
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(CornishPixieModel.LAYER_LOCATION, CornishPixieModel::createBodyLayer);
            event.registerLayerDefinition(NifflerModel.LAYER_LOCATION, NifflerModel::createBodyLayer);
            event.registerLayerDefinition(DementorModel.LAYER_LOCATION, DementorModel::createBodyLayer);
            event.registerLayerDefinition(TrollModel.LAYER_LOCATION, TrollModel::createBodyLayer);
            event.registerLayerDefinition(UmbralArchmageModel.LAYER_LOCATION, UmbralArchmageModel::createBodyLayer);
        });
        modEventBus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpriteSet(MagicParticles.SPELL_GLYPH.get(), SpellGlyphParticle.Provider::new));
        modEventBus.addListener((RegisterColorHandlersEvent.BlockTintSources event) ->
                event.register(List.of(BlockTintSources.constant(CONJURED_STONE_TINT)), MagicBlocks.CONJURED_STONE.get()));
        modEventBus.addListener(SpellVisualRenderer::registerPipelines);
        modEventBus.addListener(WandRenderExtensions::register);
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> ClientKeybinds.register(event));
        modEventBus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.HOTBAR, TcMagic.id("spell_hotbar"), SpellHotbarHud::render));
        modEventBus.addListener((RegisterClientPayloadHandlersEvent event) -> {
            event.register(ActiveSpellPayload.TYPE, (payload, context) -> ClientMagicState.setActiveSpells(payload.spells()));
            event.register(SpellVisualPayload.TYPE, (payload, context) -> WandCastAnimator.onVisual(payload));
            event.register(SyncSpellTalentsPayload.TYPE, (payload, context) -> ClientMagicState.setSpellTalents(payload.talents()));
            event.register(SyncConfigPayload.TYPE, (payload, context) -> ClientMagicState.setMaxBonusTalentPoints(payload.maxBonusTalentPoints()));
            event.register(OreSensePayload.TYPE, (payload, context) -> ClientMagicState.setOreSense(payload));
        });
        NeoForge.EVENT_BUS.register(new ClientCastController());
        NeoForge.EVENT_BUS.register(new SpellVisualRenderer());
    }
}
