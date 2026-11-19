package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import tc.magiccraft.TcMagic;

/** Server to client: syncs server-configured progression limits needed by UI and tooltips. */
public record SyncConfigPayload(int maxBonusTalentPoints) implements CustomPacketPayload {
    public static final Type<SyncConfigPayload> TYPE = new Type<>(TcMagic.id("sync_config"));
    public static final StreamCodec<ByteBuf, SyncConfigPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncConfigPayload::maxBonusTalentPoints,
            SyncConfigPayload::new);

    public SyncConfigPayload {
        maxBonusTalentPoints = Math.max(0, maxBonusTalentPoints);
    }

    @Override
    public Type<SyncConfigPayload> type() {
        return TYPE;
    }
}
