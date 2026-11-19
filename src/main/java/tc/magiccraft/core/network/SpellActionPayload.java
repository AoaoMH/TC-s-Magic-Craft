package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.cast.SpellCasting;

/** Client to server: triggers a talent-unlocked server movement/utility action such as Air Step. */
public record SpellActionPayload(Identifier actionId) implements CustomPacketPayload {
    public static final Type<SpellActionPayload> TYPE = new Type<>(TcMagic.id("spell_action"));
    public static final StreamCodec<ByteBuf, SpellActionPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SpellActionPayload::actionId,
            SpellActionPayload::new);

    @Override
    public Type<SpellActionPayload> type() {
        return TYPE;
    }

    static void handle(SpellActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SpellCasting.triggerAction(payload.actionId(), player);
        }
    }
}
