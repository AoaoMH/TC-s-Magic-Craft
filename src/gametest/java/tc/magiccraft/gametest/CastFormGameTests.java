package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSelection;

/** How each cast form behaves once a cast has been accepted. */
final class CastFormGameTests {
    private static final int SETTLE_TICKS = 3;
    private static final int FLIGHT_TICKS = 10;

    private CastFormGameTests() {
    }

    static void register() {
        registerToggle();
        registerChannel();
        registerProjectile();
        registerRay();
    }

    private static void registerToggle() {
        TcMagicGameTests.test("toggle/stays_on_until_cast_again", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.TOGGLE);
            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "first cast");

            helper.runAfterDelay(SETTLE_TICKS, () -> {
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.TOGGLE), "toggle is still on");
                helper.assertValueEqual(CastingGameTests.cooldown(player, TestSpells.TOGGLE), 0L, "cooldown while on");
                helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.ENDED, "second cast");
                assertEnded(helper, player, TestSpells.TOGGLE);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("toggle/releasing_use_key_keeps_it_on", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.TOGGLE);
            SpellCasting.pressUse(player);
            SpellCasting.releaseUse(player);

            helper.runAfterDelay(SETTLE_TICKS, () -> {
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.TOGGLE), "toggle is still on");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("toggle/persists_across_slot_changes_and_channels", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.TOGGLE, TestSpells.SELF_A, TestSpells.CHANNEL);
            SpellCasting.pressUse(player);
            SpellSelection.select(player, TestSpells.SELF_A);
            SpellCasting.pressUse(player);
            SpellSelection.select(player, TestSpells.CHANNEL);
            SpellCasting.pressUse(player);

            helper.runAfterDelay(SETTLE_TICKS, () -> {
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.TOGGLE), "toggle remains active while selecting and channeling other spells");
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel runs concurrently with toggle");
                SpellCasting.releaseUse(player);
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.TOGGLE), "toggle remains active after channel ends");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("toggle/ends_when_wand_leaves_main_hand", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.TOGGLE);
            SpellCasting.pressUse(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            helper.runAfterDelay(SETTLE_TICKS, () -> {
                assertEnded(helper, player, TestSpells.TOGGLE);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("toggle/ends_on_death", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.TOGGLE);
            SpellCasting.pressUse(player);
            player.setHealth(0.0F);

            helper.runAfterDelay(SETTLE_TICKS, () -> {
                assertEnded(helper, player, TestSpells.TOGGLE);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("toggle/ends_on_logout", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.TOGGLE);
            SpellCasting.pressUse(player);

            TestPlayers.logOut(helper, player);

            assertEnded(helper, player, TestSpells.TOGGLE);
            helper.succeed();
        });
    }

    private static void registerChannel() {
        TcMagicGameTests.test("channel/ends_when_use_key_is_released", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.CHANNEL);
            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "cast");

            helper.runAfterDelay(SETTLE_TICKS, () -> {
                helper.assertTrue(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel is running while held");
                SpellCasting.releaseUse(player);
                assertEnded(helper, player, TestSpells.CHANNEL);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("channel/ends_at_longest_duration", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.CHANNEL);
            SpellCasting.pressUse(player);

            helper.runAfterDelay(TestSpells.CHANNEL_TICKS - 3, () ->
                    helper.assertTrue(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel is running before its longest duration"));
            helper.runAfterDelay(TestSpells.CHANNEL_TICKS + 2, () -> {
                assertEnded(helper, player, TestSpells.CHANNEL);
                helper.succeed();
            });
        });
    }

    private static void registerProjectile() {
        TcMagicGameTests.test("projectile/affects_first_entity_hit", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.BOLT);
            Pig near = target(helper, 2.5);
            target(helper, 3.5);
            aimAt(player, near);
            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "cast");

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(TestSpells.targets(player, TestSpells.BOLT), List.<Entity>of(near), "entities affected");
                assertNoBoltLeft(helper);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("projectile/hits_targets_it_stops_just_short_of", helper -> {
            // The bolt moves 1.5 blocks a tick; these distances leave it at every offset from the target, including right in front of it.
            double[] distances = {2.0, 2.5, 3.0, 3.46, 3.48, 3.5, 3.6};
            List<ServerPlayer> casters = new ArrayList<>();
            List<Pig> pigs = new ArrayList<>();
            for (int row = 0; row < distances.length; row++) {
                double z = 0.5 + (row - distances.length / 2) * 2;
                ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, z);
                TestPlayers.holdWand(caster);
                MagicData.update(caster, data -> data.withLearned(TestSpells.BOLT));
                Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(0.5 + distances[row], caster.getEyeHeight() - 0.45, z));
                pig.setNoGravity(true);
                aimAt(caster, pig);
                SpellCasting.pressUse(caster);
                casters.add(caster);
                pigs.add(pig);
            }

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                for (int row = 0; row < distances.length; row++) {
                    helper.assertValueEqual(TestSpells.targets(casters.get(row), TestSpells.BOLT), List.<Entity>of(pigs.get(row)),
                            "entities affected at distance " + distances[row]);
                }
                helper.succeed();
            });
        });
        TcMagicGameTests.test("projectile/stops_at_solid_block", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.BOLT);
            Pig pig = target(helper, 3.5);
            wall(helper);
            aimAt(player, pig);
            SpellCasting.pressUse(player);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(TestSpells.targets(player, TestSpells.BOLT), List.<Entity>of(), "entities affected");
                assertNoBoltLeft(helper);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("projectile/vanishes_beyond_range", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.BOLT);
            Pig pig = target(helper, TestSpells.BOLT_RANGE + 2.5);
            aimAt(player, pig);
            SpellCasting.pressUse(player);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(TestSpells.targets(player, TestSpells.BOLT), List.<Entity>of(), "entities affected");
                assertNoBoltLeft(helper);
                helper.succeed();
            });
        });
        TcMagicGameTests.test("projectile/affects_players_when_pvp_is_on", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.BOLT);
            ServerPlayer victim = TestPlayers.spawn(helper, 3.5, 0, 0.5);
            aimAt(player, victim);
            SpellCasting.pressUse(player);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(TestSpells.targets(player, TestSpells.BOLT), List.<Entity>of(victim), "entities affected");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("projectile/spares_players_when_pvp_is_off", TcMagicGameTests.Environment.PVP_OFF, helper -> {
            helper.assertFalse(helper.getLevel().isPvpAllowed(), "PvP is off for this test");
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.BOLT);
            ServerPlayer victim = TestPlayers.spawn(helper, 3.5, 0, 0.5);
            aimAt(player, victim);
            SpellCasting.pressUse(player);

            helper.runAfterDelay(FLIGHT_TICKS, () -> {
                helper.assertValueEqual(TestSpells.targets(player, TestSpells.BOLT), List.<Entity>of(), "entities affected");
                assertNoBoltLeft(helper);
                helper.succeed();
            });
        });
    }

    private static void registerRay() {
        TcMagicGameTests.test("ray/affects_target_in_line_of_sight", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.RAY);
            Pig pig = target(helper, 5.5);
            aimAt(player, pig);

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "cast");
            helper.assertValueEqual(TestSpells.targets(player, TestSpells.RAY), List.<Entity>of(pig), "entities affected");
            helper.succeed();
        });
        TcMagicGameTests.test("ray/is_blocked_by_solid_block", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.RAY);
            Pig pig = target(helper, 5.5);
            wall(helper);
            aimAt(player, pig);
            SpellCasting.pressUse(player);

            helper.assertValueEqual(TestSpells.targets(player, TestSpells.RAY), List.<Entity>of(), "entities affected");
            helper.succeed();
        });
        TcMagicGameTests.test("ray/ignores_targets_behind_the_caster", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.RAY);
            Pig ahead = target(helper, 5.5);
            target(helper, -3.5);
            aimAt(player, ahead);
            SpellCasting.pressUse(player);

            helper.assertValueEqual(TestSpells.targets(player, TestSpells.RAY), List.<Entity>of(ahead), "entities affected");
            helper.succeed();
        });
        TcMagicGameTests.test("ray/ignores_targets_beyond_range", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.RAY);
            player.snapTo(player.getX() - 6.0, player.getY(), player.getZ());
            Pig pig = target(helper, 5.5);
            aimAt(player, pig);
            SpellCasting.pressUse(player);

            helper.assertValueEqual(TestSpells.targets(player, TestSpells.RAY), List.<Entity>of(), "entities affected");
            helper.succeed();
        });
    }

    /** A motionless pig on the caster's row, {@code distance} blocks along +X from the caster. */
    private static Pig target(GameTestHelper helper, double distance) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(0.5 + distance, 0, 0.5));
        pig.setNoGravity(true);
        return pig;
    }

    /** A two-block-high wall between the caster and anything two or more blocks along +X. */
    private static void wall(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 0, 0), Blocks.STONE);
        helper.setBlock(new BlockPos(2, 1, 0), Blocks.STONE);
    }

    private static void aimAt(ServerPlayer player, Entity target) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    private static void assertEnded(GameTestHelper helper, ServerPlayer player, Identifier spell) {
        helper.assertFalse(SpellCasting.isActive(player, spell), "effect is no longer running");
        helper.assertValueEqual(TestSpells.count(player, spell, "end"), 1, "times the effect was ended");
        helper.assertTrue(CastingGameTests.cooldown(player, spell) > 0, "cooldown started when the effect ended");
    }

    private static void assertNoBoltLeft(GameTestHelper helper) {
        List<SpellBolt> bolts = helper.getLevel().getEntitiesOfClass(SpellBolt.class, helper.getBoundsWithPadding());
        helper.assertValueEqual(bolts.size(), 0, "spell bolts still flying");
    }
}
