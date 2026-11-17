package tc.magiccraft.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.progression.TalentProgress;

/** Client to server: request allocating one talent node in the active talent tree. */
public record AllocateTalentPayload(Identifier nodeId) implements CustomPacketPayload {
    public static final Type<AllocateTalentPayload> TYPE = new Type<>(TcMagic.id("allocate_talent"));
    public static final StreamCodec<ByteBuf, AllocateTalentPayload> STREAM_CODEC = Identifier.STREAM_CODEC
            .map(AllocateTalentPayload::new, AllocateTalentPayload::nodeId);

    @Override
    public Type<AllocateTalentPayload> type() {
        return TYPE;
    }

    static void handle(AllocateTalentPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            TalentProgress.allocate(player, payload.nodeId());
        }
    }
}
