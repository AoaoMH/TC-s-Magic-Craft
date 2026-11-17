package tc.magiccraft.core.network;

import java.util.Optional;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.SpellSelection;
import tc.magiccraft.core.player.SpellSlot;

/** Client to server: bind a learned spell (or empty to clear) to a trigger slot. */
public record BindSpellPayload(SpellSlot slot, Optional<Identifier> spell) implements CustomPacketPayload {
    public static final Type<BindSpellPayload> TYPE = new Type<>(TcMagic.id("bind_spell"));
    public static final StreamCodec<ByteBuf, BindSpellPayload> STREAM_CODEC = StreamCodec.composite(
            SpellSlot.STREAM_CODEC, BindSpellPayload::slot,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), BindSpellPayload::spell,
            BindSpellPayload::new);

    @Override
    public Type<BindSpellPayload> type() {
        return TYPE;
    }

    static void handle(BindSpellPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SpellSelection.bind(player, payload.slot(), payload.spell());
        }
    }
}
