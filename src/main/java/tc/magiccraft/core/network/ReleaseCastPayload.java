package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.SpellSlot;

/** Client to server: release a held channel cast started from one trigger slot. */
public record ReleaseCastPayload(SpellSlot slot) implements CustomPacketPayload {
    public static final Type<ReleaseCastPayload> TYPE = new Type<>(TcMagic.id("release_cast"));
    public static final StreamCodec<ByteBuf, ReleaseCastPayload> STREAM_CODEC = SpellSlot.STREAM_CODEC.map(ReleaseCastPayload::new, ReleaseCastPayload::slot);

    @Override
    public Type<ReleaseCastPayload> type() {
        return TYPE;
    }

    static void handle(ReleaseCastPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SpellCasting.releaseSlot(player, payload.slot());
        }
    }
}
