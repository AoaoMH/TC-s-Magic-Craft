package tc.magiccraft.core.network;

import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

/** Server to client: every sustained spell currently active for the local player. */
public record ActiveSpellPayload(List<Identifier> spells) implements CustomPacketPayload {
    public static final Type<ActiveSpellPayload> TYPE = new Type<>(TcMagic.id("active_spell"));
    public static final StreamCodec<ByteBuf, ActiveSpellPayload> STREAM_CODEC = Identifier.STREAM_CODEC
            .apply(ByteBufCodecs.list())
            .map(ActiveSpellPayload::new, ActiveSpellPayload::spells);

    public ActiveSpellPayload {
        spells = List.copyOf(spells);
    }

    @Override
    public Type<ActiveSpellPayload> type() {
        return TYPE;
    }
}
