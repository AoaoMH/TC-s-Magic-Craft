package tc.magiccraft.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import java.util.Optional;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSelection;
import tc.magiccraft.core.player.SpellSlot;

/** The checks every cast goes through, and cooldowns. */
final class CastingGameTests {
    private CastingGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("casting/succeeds_when_all_conditions_hold", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.SUCCESS, "cast result");
            helper.assertValueEqual(TestSpells.count(player, TestSpells.SELF_A, "apply"), 1, "times the spell took effect");
            helper.assertValueEqual(cooldown(player, TestSpells.SELF_A), (long) TestSpells.COOLDOWN_TICKS, "cooldown started");
            helper.succeed();
        });
        TcMagicGameTests.test("casting/rejects_dead_player", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            player.setHealth(0.0F);

            assertRejected(helper, player, TestSpells.SELF_A, CastResult.NOT_ALIVE);
        });
        TcMagicGameTests.test("casting/rejects_spectator", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            player.setGameMode(GameType.SPECTATOR);

            assertRejected(helper, player, TestSpells.SELF_A, CastResult.SPECTATOR);
        });
        TcMagicGameTests.test("casting/rejects_empty_main_hand", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            assertRejected(helper, player, TestSpells.SELF_A, CastResult.NO_WAND);
        });
        TcMagicGameTests.test("casting/rejects_wand_in_off_hand_only", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BLAZE_ROD));

            assertRejected(helper, player, TestSpells.SELF_A, CastResult.NO_WAND);
        });
        TcMagicGameTests.test("casting/rejects_when_nothing_selected", helper -> {
            ServerPlayer player = caster(helper);

            helper.assertValueEqual(SpellCasting.pressUse(player), CastResult.NO_SPELL_SELECTED, "cast result");
            helper.succeed();
        });
        TcMagicGameTests.test("casting/rejects_unlearned_spell", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_B);

            assertRejected(helper, player, TestSpells.SELF_A, CastResult.NOT_LEARNED);
        });
        TcMagicGameTests.test("casting/rejects_spell_that_no_longer_exists", helper -> {
            Identifier removed = TcMagicGameTests.id("removed_spell");
            ServerPlayer player = caster(helper, removed);

            assertRejected(helper, player, removed, CastResult.UNKNOWN_SPELL);
        });
        TcMagicGameTests.test("casting/rejects_spell_on_cooldown", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            SpellCasting.cast(player, TestSpells.SELF_A);
            long remaining = cooldown(player, TestSpells.SELF_A);

            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.ON_COOLDOWN, "second cast result");
            helper.assertValueEqual(TestSpells.count(player, TestSpells.SELF_A, "apply"), 1, "times the spell took effect");
            helper.assertValueEqual(cooldown(player, TestSpells.SELF_A), remaining, "remaining cooldown");
            helper.succeed();
        });
        TcMagicGameTests.test("casting/no_target_starts_no_cooldown", helper -> {
            ServerPlayer player = caster(helper, TestSpells.CHANNEL_NO_TARGET);

            assertRejected(helper, player, TestSpells.CHANNEL_NO_TARGET, CastResult.NO_TARGET);
        });
        TcMagicGameTests.test("casting/hotbar_and_left_slots_cast_independently", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A, TestSpells.SELF_B, TestSpells.CHANNEL);
            SpellSelection.bind(player, SpellSlot.LEFT, Optional.of(TestSpells.SELF_B));
            SpellSelection.bind(player, SpellSlot.HOTBAR_4, Optional.of(TestSpells.CHANNEL));

            helper.assertValueEqual(SpellCasting.castSlot(player, SpellSlot.LEFT), CastResult.SUCCESS, "left slot cast");
            helper.assertValueEqual(TestSpells.count(player, TestSpells.SELF_B, "apply"), 1, "left spell applied");

            helper.assertValueEqual(SpellCasting.castSlot(player, SpellSlot.HOTBAR_4), CastResult.SUCCESS, "hotbar channel cast");
            helper.assertTrue(SpellCasting.isActive(player, TestSpells.CHANNEL), "hotbar channel active");
            // Releasing right click must not stop a channel started by hotbar 4.
            SpellCasting.releaseSlot(player, SpellSlot.RIGHT);
            helper.assertTrue(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel still active after releasing right slot");
            SpellCasting.releaseSlot(player, SpellSlot.HOTBAR_4);
            helper.assertFalse(SpellCasting.isActive(player, TestSpells.CHANNEL), "channel ended when hotbar 4 released");
            helper.succeed();
        });

        TcMagicGameTests.test("cooldown/is_separate_for_each_spell", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A, TestSpells.SELF_B);
            SpellCasting.cast(player, TestSpells.SELF_A);

            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_B), CastResult.SUCCESS, "cast of the other spell");
            helper.succeed();
        });
        TcMagicGameTests.test("cooldown/expires", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            SpellCasting.cast(player, TestSpells.SELF_A);

            helper.runAfterDelay(TestSpells.COOLDOWN_TICKS - 5, () ->
                    helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.ON_COOLDOWN, "cast just before the cooldown ends"));
            helper.runAfterDelay(TestSpells.COOLDOWN_TICKS + 1, () -> {
                helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.SUCCESS, "cast after the cooldown ended");
                helper.succeed();
            });
        });
        TcMagicGameTests.test("cooldown/survives_relog", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            SpellCasting.cast(player, TestSpells.SELF_A);

            ServerPlayer relogged = TestPlayers.relog(helper, player);
            TestPlayers.holdWand(relogged);

            helper.assertValueEqual(SpellCasting.cast(relogged, TestSpells.SELF_A), CastResult.ON_COOLDOWN, "cast after relog");
            helper.succeed();
        });
        TcMagicGameTests.test("cooldown/survives_death", helper -> {
            ServerPlayer player = caster(helper, TestSpells.SELF_A);
            SpellCasting.cast(player, TestSpells.SELF_A);

            ServerPlayer respawned = TestPlayers.dieAndRespawn(helper, player);
            TestPlayers.holdWand(respawned);

            helper.assertValueEqual(SpellCasting.cast(respawned, TestSpells.SELF_A), CastResult.ON_COOLDOWN, "cast after respawn");
            helper.succeed();
        });
    }

    /** A survival player at the test origin holding a wand, knowing the given spells. */
    static ServerPlayer caster(GameTestHelper helper, Identifier... spells) {
        ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
        TestPlayers.holdWand(player);
        for (Identifier spell : spells) {
            MagicData.update(player, data -> data.withLearned(spell));
        }
        return player;
    }

    static long cooldown(ServerPlayer player, Identifier spell) {
        return MagicData.of(player).cooldownRemaining(spell, player.level().getGameTime());
    }

    private static void assertRejected(GameTestHelper helper, ServerPlayer player, Identifier spell, CastResult expected) {
        helper.assertValueEqual(SpellCasting.cast(player, spell), expected, "cast result");
        helper.assertValueEqual(TestSpells.count(player, spell, "apply") + TestSpells.count(player, spell, "begin"), 0, "times the spell took effect");
        helper.assertValueEqual(cooldown(player, spell), 0L, "cooldown after a rejected cast");
        helper.succeed();
    }
}
