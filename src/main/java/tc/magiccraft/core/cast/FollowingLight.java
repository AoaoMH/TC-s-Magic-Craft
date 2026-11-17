package tc.magiccraft.core.cast;

import java.util.Optional;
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
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.player.MagicData;

/**
 * A real light source that follows a player: one vanilla light block at the player's head, moved
 * as the player moves. It only ever takes the place of air. Where it currently is, is stored in the
 * player's data, so a light left behind by a crash is removed the next time that player logs in.
 */
@EventBusSubscriber(modid = TcMagic.MODID)
public final class FollowingLight {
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

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }
}
