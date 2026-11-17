package tc.magiccraft.client;

import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import tc.magiccraft.TcMagic;
import tc.magiccraft.client.gui.SpellHotbarHud;
import tc.magiccraft.core.MagicEntities;
import tc.magiccraft.core.network.ActiveSpellPayload;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.network.SyncTalentTreePayload;

@Mod(value = TcMagic.MODID, dist = Dist.CLIENT)
public final class TcMagicClient {
    public TcMagicClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(MagicEntities.SPELL_BOLT.get(), NoopRenderer::new));
        modEventBus.addListener(WandRenderExtensions::register);
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> ClientKeybinds.register(event));
        modEventBus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.HOTBAR, TcMagic.id("spell_hotbar"), SpellHotbarHud::render));
        modEventBus.addListener((RegisterClientPayloadHandlersEvent event) -> {
            event.register(ActiveSpellPayload.TYPE, (payload, context) -> ClientMagicState.setActiveSpells(payload.spells()));
            event.register(SpellVisualPayload.TYPE, (payload, context) -> WandCastAnimator.onVisual(payload));
            event.register(SyncTalentTreePayload.TYPE, (payload, context) -> ClientMagicState.setTalentTree(payload.tree()));
        });
        NeoForge.EVENT_BUS.register(new ClientCastController());
        NeoForge.EVENT_BUS.register(new SpellVisualRenderer());
    }
}
