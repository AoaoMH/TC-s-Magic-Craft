package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.cast.SpellCasting;

/** Client to server: trigger the held wand's innate basic cast when left click has no bound spell. */
public record BasicCastPayload() implements CustomPacketPayload {
    public static final BasicCastPayload INSTANCE = new BasicCastPayload();
    public static final Type<BasicCastPayload> TYPE = new Type<>(TcMagic.id("basic_cast"));
    public static final StreamCodec<ByteBuf, BasicCastPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<BasicCastPayload> type() {
        return TYPE;
    }

    static void handle(BasicCastPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SpellCasting.castBasic(player);
        }
    }
}
