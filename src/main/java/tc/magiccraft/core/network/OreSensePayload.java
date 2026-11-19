package tc.magiccraft.core.network;

import java.util.List;
import java.util.function.BiConsumer;

import io.netty.buffer.ByteBuf;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import tc.magiccraft.TcMagic;

/**
 * Server to client: highlighted block positions (ores / treasure) and optional entity IDs for
 * Ore Sense. Sent exclusively to the caster (and nearby teammates when Shared Vision is active).
 */
public record OreSensePayload(
        int durationTicks,
        List<BlockHighlight> blocks,
        List<Integer> entityIds) implements CustomPacketPayload {
    @Nullable
    private static volatile BiConsumer<ServerPlayer, OreSensePayload> sendObserverForTest;

    public record BlockHighlight(BlockPos pos, int color, Identifier blockId) {
        public static final StreamCodec<ByteBuf, BlockHighlight> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, BlockHighlight::pos,
                ByteBufCodecs.INT, BlockHighlight::color,
                Identifier.STREAM_CODEC, BlockHighlight::blockId,
                BlockHighlight::new);
    }

    public static final Type<OreSensePayload> TYPE = new Type<>(TcMagic.id("ore_sense"));
    public static final StreamCodec<ByteBuf, OreSensePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OreSensePayload::durationTicks,
            BlockHighlight.STREAM_CODEC.apply(ByteBufCodecs.list()), OreSensePayload::blocks,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), OreSensePayload::entityIds,
            OreSensePayload::new);

    public OreSensePayload {
        blocks = List.copyOf(blocks);
        entityIds = List.copyOf(entityIds);
    }

    @Override
    public Type<OreSensePayload> type() {
        return TYPE;
    }

    public static void sendTo(ServerPlayer viewer, int durationTicks, List<BlockHighlight> blocks, List<Integer> entityIds) {
        OreSensePayload payload = new OreSensePayload(durationTicks, blocks, entityIds);
        BiConsumer<ServerPlayer, OreSensePayload> observer = sendObserverForTest;
        if (observer != null) {
            observer.accept(viewer, payload);
        }
        if (viewer.connection != null
                && viewer.connection.isAcceptingMessages()
                && viewer.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(viewer, payload);
        }
    }

    public static void setSendObserverForTest(@Nullable BiConsumer<ServerPlayer, OreSensePayload> observer) {
        sendObserverForTest = observer;
    }
}
