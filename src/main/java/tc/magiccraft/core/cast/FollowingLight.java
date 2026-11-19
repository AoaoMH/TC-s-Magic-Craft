package tc.magiccraft.core.cast;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.MagicData;

/**
 * A real light source that follows a player: one vanilla light block at the player's head, moved
 * as the player moves. It only ever takes the place of air. Where it currently is, is stored in the
 * player's data, so a light left behind by a crash is removed the next time that player logs in.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class FollowingLight {
    public static final int MAX_BEACONS = 3;
    public static final int BEACON_DURATION_TICKS = 12000;
    private static final Map<UUID, Deque<BeaconEntry>> BEACONS = new HashMap<>();

    private record BeaconEntry(GlobalPos pos, long expiresAtTick) {
    }

    private FollowingLight() {
    }

    /** Puts the light where the player is now. Call every tick while the light should be on. */
    public static void follow(ServerPlayer player) {
        Optional<GlobalPos> current = MagicData.of(player).lightPos();
        Optional<GlobalPos> wanted = findSpot(player, current);
        if (current.equals(wanted)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        current.ifPresent(pos -> remove(server, pos));
        wanted.ifPresent(pos -> player.level().setBlockAndUpdate(pos.pos(), Blocks.LIGHT.defaultBlockState()));
        MagicData.update(player, data -> data.withLightPos(wanted));
    }

    /** Removes the player's light, if there is one. */
    public static void clear(ServerPlayer player) {
        Optional<GlobalPos> current = MagicData.of(player).lightPos();
        if (current.isPresent()) {
            remove(player.level().getServer(), current.get());
            MagicData.update(player, data -> data.withLightPos(Optional.empty()));
        }
    }

    /** Leaves a stationary light block at the player's current air spot for 10 minutes (max 3). */
    public static Optional<GlobalPos> placeBeacon(ServerPlayer player) {
        Optional<GlobalPos> spot = findSpot(player, Optional.empty());
        if (spot.isEmpty()) {
            return Optional.empty();
        }
        GlobalPos target = spot.get();
        ServerLevel level = player.level();
        level.setBlockAndUpdate(target.pos(), Blocks.LIGHT.defaultBlockState());
        Deque<BeaconEntry> deque = BEACONS.computeIfAbsent(player.getUUID(), ignored -> new ArrayDeque<>());
        long now = level.getGameTime();
        deque.removeIf(existing -> existing.pos().equals(target));
        while (deque.size() >= MAX_BEACONS) {
            BeaconEntry oldest = deque.removeFirst();
            removeBeaconBlock(level.getServer(), oldest.pos());
        }
        deque.addLast(new BeaconEntry(target, now + BEACON_DURATION_TICKS));
        return Optional.of(target);
    }

    public static int beaconCount(ServerPlayer player) {
        Deque<BeaconEntry> deque = BEACONS.get(player.getUUID());
        return deque != null ? deque.size() : 0;
    }

    /**
     * Finds the best non-solid air spot for the invisible light block around the player's head,
     * staying safely out of solid ceilings/walls in 2-block-high tunnels.
     */
    private static Optional<GlobalPos> findSpot(ServerPlayer player, Optional<GlobalPos> current) {
        ServerLevel level = player.level();
        return Stream.of(BlockPos.containing(player.getEyePosition()), player.blockPosition())
                .map(pos -> GlobalPos.of(level.dimension(), pos))
                .filter(pos -> level.getBlockState(pos.pos()).isAir() || current.filter(pos::equals).isPresent())
                .findFirst();
    }

    private static void remove(MinecraftServer server, GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        if (level != null && level.getBlockState(pos.pos()).is(Blocks.LIGHT)) {
            level.setBlockAndUpdate(pos.pos(), Blocks.AIR.defaultBlockState());
        }
    }

    private static void removeBeaconBlock(MinecraftServer server, GlobalPos pos) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (MagicData.of(player).lightPos().filter(pos::equals).isPresent()) {
                return;
            }
        }
        remove(server, pos);
    }

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (BEACONS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Deque<BeaconEntry>>> mapIt = BEACONS.entrySet().iterator();
        while (mapIt.hasNext()) {
            Deque<BeaconEntry> deque = mapIt.next().getValue();
            while (!deque.isEmpty()) {
                BeaconEntry head = deque.peekFirst();
                ServerLevel level = server.getLevel(head.pos().dimension());
                if (level == null || level.getGameTime() >= head.expiresAtTick()) {
                    deque.removeFirst();
                    removeBeaconBlock(server, head.pos());
                } else {
                    break;
                }
            }
            if (deque.isEmpty()) {
                mapIt.remove();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BEACONS.clear();
    }
}
