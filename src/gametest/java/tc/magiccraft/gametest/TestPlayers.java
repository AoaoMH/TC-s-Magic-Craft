package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Real {@link ServerPlayer}s without a client behind them. They are in the server's player list,
 * but nothing ticks them, so tests position and aim them explicitly.
 */
final class TestPlayers {
    private static final Map<GameTestInfo, List<ServerPlayer>> PLAYERS = new WeakHashMap<>();
    private static int counter;

    private TestPlayers() {
    }

    /** A living survival player standing at the given position relative to the test origin. */
    static ServerPlayer spawn(GameTestHelper helper, double x, double y, double z) {
        ServerLevel level = helper.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "tester" + counter++);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        join(helper, player);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 pos = helper.absoluteVec(new Vec3(x, y, z));
        player.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        level.getChunkSource().move(player);
        return player;
    }

    /** Logs the player out and back in, loading the saved data the way a real login does. */
    static ServerPlayer relog(GameTestHelper helper, ServerPlayer player) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getPlayerList().remove(player);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        player.saveWithoutId(saved);

        ServerPlayer fresh = new ServerPlayer(server, helper.getLevel(), player.getGameProfile(), ClientInformation.createDefault());
        fresh.load(TagValueInput.create(ProblemReporter.DISCARDING, fresh.registryAccess(), saved.buildResult()));
        tracked(helper).remove(player);
        join(helper, fresh);
        return fresh;
    }

    /** Kills the player and respawns them, as if they had clicked "Respawn". */
    static ServerPlayer dieAndRespawn(GameTestHelper helper, ServerPlayer player) {
        player.setHealth(0.0F);
        ServerPlayer respawned = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        List<ServerPlayer> tracked = tracked(helper);
        tracked.remove(player);
        tracked.add(respawned);
        return respawned;
    }

    static void logOut(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        tracked(helper).remove(player);
    }

    static void holdWand(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BLAZE_ROD));
    }

    /**
     * Lets the player take damage. The game protects players until their client reports that it
     * has finished loading, which a player without a client never does.
     */
    static void makeVulnerable(ServerPlayer player) {
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
    }

    private static void join(GameTestHelper helper, ServerPlayer player) {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(player.getGameProfile(), false);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        tracked(helper).add(player);
    }

    private static List<ServerPlayer> tracked(GameTestHelper helper) {
        return PLAYERS.computeIfAbsent(helper.testInfo, info -> {
            info.addListener(new LogOutWhenDone());
            return new ArrayList<>();
        });
    }

    private static final class LogOutWhenDone implements GameTestListener {
        @Override
        public void testStructureLoaded(GameTestInfo testInfo) {
        }

        @Override
        public void testPassed(GameTestInfo testInfo, GameTestRunner runner) {
            logOutAll(testInfo);
        }

        @Override
        public void testFailed(GameTestInfo testInfo, GameTestRunner runner) {
            logOutAll(testInfo);
        }

        @Override
        public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {
        }

        private static void logOutAll(GameTestInfo testInfo) {
            List<ServerPlayer> players = PLAYERS.remove(testInfo);
            if (players != null) {
                for (ServerPlayer player : players) {
                    testInfo.getLevel().getServer().getPlayerList().remove(player);
                }
            }
        }
    }
}
