package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.TalentTree;

/** Server to client: syncs the server's active validated talent tree definition. */
public record SyncTalentTreePayload(TalentTree tree) implements CustomPacketPayload {
    public static final Type<SyncTalentTreePayload> TYPE = new Type<>(TcMagic.id("sync_talent_tree"));
    public static final StreamCodec<ByteBuf, SyncTalentTreePayload> STREAM_CODEC = TalentTree.STREAM_CODEC
            .map(SyncTalentTreePayload::new, SyncTalentTreePayload::tree);

    @Override
    public Type<SyncTalentTreePayload> type() {
        return TYPE;
    }
}
