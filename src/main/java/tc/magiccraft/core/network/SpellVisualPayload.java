package tc.magiccraft.core.network;

import java.util.function.Consumer;
import java.util.function.IntFunction;

import org.jspecify.annotations.Nullable;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import tc.magiccraft.TcMagic;

/**
 * Server to client: transient wand animations, instant hitscan spell beams, levitation tether
 * links, and Protego shield visuals visible to the caster and nearby players.
 */
public record SpellVisualPayload(
        int casterId,
        Kind kind,
        int targetId,
        double targetX,
        double targetY,
        double targetZ,
        int color) implements CustomPacketPayload {
    private static final double BROADCAST_RADIUS_SQR = 64.0 * 64.0;
    private static @Nullable Consumer<SpellVisualPayload> broadcastObserver;

    public enum Kind {
        FLICK_BOLT,
        CAST_FLICK,
        BEAM,
        LIGHT_LIFT,
        LEVITATE_START,
        LEVITATE_END,
        WARD_START,
        WARD_END,
        DEFLECT_SPARK,
        STUN_START,
        STUN_END,
        WISP_START,
        WISP_END,
        CRIT_HIT,
        CHAIN_ARC,
        /** The hit carried an element its target is weak to. */
        WEAK_HIT,
        /** The hit carried an element its target resists. */
        RESIST_HIT,
        /** A boss wind-up or summoning omen at the target position. */
        OMEN;

        private static final IntFunction<Kind> BY_ID = ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.CLAMP);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Kind::ordinal);
    }

    public static final Type<SpellVisualPayload> TYPE = new Type<>(TcMagic.id("spell_visual"));
    public static final StreamCodec<ByteBuf, SpellVisualPayload> STREAM_CODEC = StreamCodec.of(
            (buf, value) -> {
                ByteBufCodecs.VAR_INT.encode(buf, value.casterId);
                Kind.STREAM_CODEC.encode(buf, value.kind);
                ByteBufCodecs.VAR_INT.encode(buf, value.targetId);
                buf.writeDouble(value.targetX);
                buf.writeDouble(value.targetY);
                buf.writeDouble(value.targetZ);
                buf.writeInt(value.color);
            },
            buf -> new SpellVisualPayload(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    Kind.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readInt()));

    @Override
    public Type<SpellVisualPayload> type() {
        return TYPE;
    }

    public Vec3 targetPos() {
        return new Vec3(targetX, targetY, targetZ);
    }

    /** Lets game tests see every broadcast payload, including ones with no viewer in range. */
    public static void setBroadcastObserverForTest(@Nullable Consumer<SpellVisualPayload> observer) {
        broadcastObserver = observer;
    }

    public static void broadcast(ServerPlayer caster, Kind kind, int targetId, Vec3 targetPos, int color) {
        broadcastNearby(caster.level(), caster.position(), caster.getId(), kind, targetId, targetPos, color);
    }

    public static void broadcastNearby(
            ServerLevel level,
            Vec3 origin,
            int casterId,
            Kind kind,
            int targetId,
            Vec3 targetPos,
            int color) {
        SpellVisualPayload payload = new SpellVisualPayload(casterId, kind, targetId, targetPos.x, targetPos.y, targetPos.z, color);
        if (broadcastObserver != null) {
            broadcastObserver.accept(payload);
        }
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(origin) <= BROADCAST_RADIUS_SQR
                    && viewer.connection != null
                    && viewer.connection.isAcceptingMessages()
                    && viewer.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(viewer, payload);
            }
        }
    }
}
