package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.TalentProgress;

/** Client to server: requests resetting every talent selection on a single spell. */
public record ResetSpellTalentsPayload(Identifier spellId) implements CustomPacketPayload {
    public static final Type<ResetSpellTalentsPayload> TYPE = new Type<>(TcMagic.id("reset_spell_talents"));
    public static final StreamCodec<ByteBuf, ResetSpellTalentsPayload> STREAM_CODEC = Identifier.STREAM_CODEC
            .map(ResetSpellTalentsPayload::new, ResetSpellTalentsPayload::spellId);

    @Override
    public Type<ResetSpellTalentsPayload> type() {
        return TYPE;
    }

    static void handle(ResetSpellTalentsPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            TalentProgress.resetSpell(player, payload.spellId());
        }
    }
}
