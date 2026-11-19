package tc.magiccraft.gametest;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellSelection;
import tc.magiccraft.core.player.SpellSlot;

final class PlayerDataGameTests {
    private PlayerDataGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("playerdata/survives_relog", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData before = fill(helper, player);

            ServerPlayer relogged = TestPlayers.relog(helper, player);

            // Logging in removes a light that was left behind, so that one field is expected to be cleared.
            helper.assertValueEqual(MagicData.of(relogged), before.withLightPos(Optional.empty()), "magic data after relog");
            helper.succeed();
        });
        TcMagicGameTests.test("playerdata/survives_death", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData before = fill(helper, player);

            ServerPlayer respawned = TestPlayers.dieAndRespawn(helper, player);

            helper.assertValueEqual(MagicData.of(respawned), before, "magic data after death");
            helper.succeed();
        });
        TcMagicGameTests.test("playerdata/new_player_starts_empty", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);

            helper.assertValueEqual(MagicData.of(player), MagicData.EMPTY, "magic data of a new player");
            helper.succeed();
        });
        TcMagicGameTests.test("selection/accepts_learned_spell", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A).withLearned(TestSpells.SELF_B));

            helper.assertTrue(SpellSelection.select(player, TestSpells.SELF_B), "selecting a learned spell is accepted");
            helper.assertValueEqual(MagicData.of(player).selectedSpell(), Optional.of(TestSpells.SELF_B), "selected spell");
            helper.succeed();
        });
        TcMagicGameTests.test("selection/rejects_unlearned_spell", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A));

            helper.assertFalse(SpellSelection.select(player, TestSpells.SELF_B), "selecting an unlearned spell is rejected");
            helper.assertValueEqual(MagicData.of(player).selectedSpell(), Optional.of(TestSpells.SELF_A), "selected spell");
            helper.succeed();
        });
        TcMagicGameTests.test("selection/first_learned_spell_is_selected", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData.update(player, data -> data.withLearned(TestSpells.SELF_B).withLearned(TestSpells.SELF_A));

            helper.assertValueEqual(MagicData.of(player).selectedSpell(), Optional.of(TestSpells.SELF_B), "selected spell");
            helper.succeed();
        });
        TcMagicGameTests.test("selection/binds_left_and_hotbar_slots", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            MagicData.update(player, data -> data.withLearned(TestSpells.SELF_A).withLearned(TestSpells.SELF_B));

            helper.assertTrue(SpellSelection.bind(player, SpellSlot.LEFT, Optional.of(TestSpells.SELF_B)), "binding left click");
            helper.assertTrue(SpellSelection.bind(player, SpellSlot.HOTBAR_3, Optional.of(TestSpells.SELF_A)), "binding hotbar 3");
            helper.assertFalse(SpellSelection.bind(player, SpellSlot.HOTBAR_4, Optional.of(TestSpells.BOLT)), "rejects unlearned spell");

            ServerPlayer relogged = TestPlayers.relog(helper, player);
            helper.assertValueEqual(MagicData.of(relogged).spellIn(SpellSlot.LEFT), Optional.of(TestSpells.SELF_B), "left slot after relog");
            helper.assertValueEqual(MagicData.of(relogged).spellIn(SpellSlot.HOTBAR_3), Optional.of(TestSpells.SELF_A), "hotbar 3 after relog");
            helper.succeed();
        });
    }

    private static MagicData fill(GameTestHelper helper, ServerPlayer player) {
        long now = helper.getLevel().getGameTime();
        GlobalPos lightPos = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(BlockPos.ZERO));
        return MagicData.update(player, data -> data
                .withLearned(TestSpells.SELF_A)
                .withLearned(TestSpells.SELF_B)
                .withLearned(TestSpells.CHANNEL)
                .withSelected(Optional.of(TestSpells.SELF_B))
                .withSlot(SpellSlot.LEFT, Optional.of(TestSpells.SELF_A))
                .withSlot(SpellSlot.HOTBAR_5, Optional.of(TestSpells.SELF_B))
                .withCooldown(TestSpells.SELF_A, now + 6000, now)
                .withProgress(5, 42)
                .withSpellTalents(Map.of(TestSpells.CHANNEL, List.of("duration_1", "duration_2")))
                .withLightPos(Optional.of(lightPos)));
    }
}
