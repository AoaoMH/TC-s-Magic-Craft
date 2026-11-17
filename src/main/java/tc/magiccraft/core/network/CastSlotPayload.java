package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.SpellSlot;

/** Client to server: trigger the spell bound to one trigger slot. */
public record CastSlotPayload(SpellSlot slot) implements CustomPacketPayload {
    public static final Type<CastSlotPayload> TYPE = new Type<>(TcMagic.id("cast_slot"));
    public static final StreamCodec<ByteBuf, CastSlotPayload> STREAM_CODEC = SpellSlot.STREAM_CODEC.map(CastSlotPayload::new, CastSlotPayload::slot);

    @Override
    public Type<CastSlotPayload> type() {
        return TYPE;
    }

    static void handle(CastSlotPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SpellCasting.castSlot(player, payload.slot());
        }
    }
}
