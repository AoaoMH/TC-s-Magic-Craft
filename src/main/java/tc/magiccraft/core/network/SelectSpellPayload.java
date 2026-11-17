package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.SpellSelection;

/** Client to server: make this spell my current one. */
public record SelectSpellPayload(Identifier spell) implements CustomPacketPayload {
    public static final Type<SelectSpellPayload> TYPE = new Type<>(TcMagic.id("select_spell"));
    public static final StreamCodec<ByteBuf, SelectSpellPayload> STREAM_CODEC = Identifier.STREAM_CODEC.map(SelectSpellPayload::new, SelectSpellPayload::spell);

    @Override
    public Type<SelectSpellPayload> type() {
        return TYPE;
    }

    static void handle(SelectSpellPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SpellSelection.select(player, payload.spell());
        }
    }
}
