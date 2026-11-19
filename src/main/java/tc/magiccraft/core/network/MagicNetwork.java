package tc.magiccraft.core.network;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class MagicNetwork {
    private static final String PROTOCOL_VERSION = "1";

    private MagicNetwork() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterPayloadHandlersEvent event) -> {
            PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
            registrar.playToServer(SelectSpellPayload.TYPE, SelectSpellPayload.STREAM_CODEC, SelectSpellPayload::handle);
            registrar.playToServer(BindSpellPayload.TYPE, BindSpellPayload.STREAM_CODEC, BindSpellPayload::handle);
            registrar.playToServer(CastSlotPayload.TYPE, CastSlotPayload.STREAM_CODEC, CastSlotPayload::handle);
            registrar.playToServer(ReleaseCastPayload.TYPE, ReleaseCastPayload.STREAM_CODEC, ReleaseCastPayload::handle);
            registrar.playToServer(BasicCastPayload.TYPE, BasicCastPayload.STREAM_CODEC, BasicCastPayload::handle);
            registrar.playToServer(UnlockSpellTalentPayload.TYPE, UnlockSpellTalentPayload.STREAM_CODEC, UnlockSpellTalentPayload::handle);
            registrar.playToServer(ResetSpellTalentsPayload.TYPE, ResetSpellTalentsPayload.STREAM_CODEC, ResetSpellTalentsPayload::handle);
            registrar.playToServer(SpellActionPayload.TYPE, SpellActionPayload.STREAM_CODEC, SpellActionPayload::handle);
            registrar.playToClient(ActiveSpellPayload.TYPE, ActiveSpellPayload.STREAM_CODEC);
            registrar.playToClient(SpellVisualPayload.TYPE, SpellVisualPayload.STREAM_CODEC);
            registrar.playToClient(SyncSpellTalentsPayload.TYPE, SyncSpellTalentsPayload.STREAM_CODEC);
            registrar.playToClient(SyncConfigPayload.TYPE, SyncConfigPayload.STREAM_CODEC);
            registrar.playToClient(OreSensePayload.TYPE, OreSensePayload.STREAM_CODEC);
        });
    }
}
