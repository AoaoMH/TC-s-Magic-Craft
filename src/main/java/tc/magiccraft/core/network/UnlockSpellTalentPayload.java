package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.TalentProgress;

/** Client to server: requests unlocking one option at a specific level of a spell's talent track. */
public record UnlockSpellTalentPayload(Identifier spellId, int level, String optionId) implements CustomPacketPayload {
    public static final Type<UnlockSpellTalentPayload> TYPE = new Type<>(TcMagic.id("unlock_spell_talent"));
    public static final StreamCodec<ByteBuf, UnlockSpellTalentPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, UnlockSpellTalentPayload::spellId,
            ByteBufCodecs.VAR_INT, UnlockSpellTalentPayload::level,
            ByteBufCodecs.STRING_UTF8, UnlockSpellTalentPayload::optionId,
            UnlockSpellTalentPayload::new);

    @Override
    public Type<UnlockSpellTalentPayload> type() {
        return TYPE;
    }

    static void handle(UnlockSpellTalentPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            TalentProgress.unlock(player, payload.spellId(), payload.level(), payload.optionId());
        }
    }
}
