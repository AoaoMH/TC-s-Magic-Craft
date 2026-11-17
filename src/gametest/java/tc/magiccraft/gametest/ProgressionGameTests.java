package tc.magiccraft.gametest;

import java.util.List;
import java.util.Optional;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.progression.TalentNode;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.progression.TalentTree;
import tc.magiccraft.core.progression.TalentTreeManager;

/** End-to-end progression, attribute scaling, talent tree validation, and admin commands. */
final class ProgressionGameTests {
    private ProgressionGameTests() {
    }

    static void register() {
        TcMagicGameTests.test("progression/attributes_attached_and_command_modifiable", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, -6.5, 0, 0.5);
            TestPlayers.holdWand(player);
            MagicData.update(player, data -> data.withLearned(TestSpells.RAY));

            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.SPELL_POWER), MagicAttributes.DEFAULT_SPELL_POWER, "default spell power");
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.COOLDOWN_REDUCTION), MagicAttributes.DEFAULT_COOLDOWN_REDUCTION, "default cdr");
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.CAST_RANGE), MagicAttributes.DEFAULT_CAST_RANGE, "default cast range");
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.PROFICIENCY_GAIN), MagicAttributes.DEFAULT_PROFICIENCY_GAIN, "default proficiency gain");

            // Target at 12 blocks is beyond TestSpells.RAY's 8-block base range until cast_range is doubled to 2.0.
            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 0, 0.5));
            pig.setNoGravity(true);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, pig.getBoundingBox().getCenter());

            SpellCasting.cast(player, TestSpells.RAY);
            helper.assertValueEqual(TestSpells.count(player, TestSpells.RAY, "hit"), 0, "target out of base 8-block range");

            run(helper, admin(helper), "attribute " + player.getScoreboardName() + " tcmagic:cast_range base set 2.0");
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.CAST_RANGE), 2.0, "modified cast range");

            MagicData.update(player, data -> data.withCooldown(TestSpells.RAY, 0L, 0L));
            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.RAY), CastResult.SUCCESS, "second ray cast");
            helper.assertValueEqual(TestSpells.count(player, TestSpells.RAY, "hit"), 1, "target hit when cast_range is doubled");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/casting_awards_proficiency_and_levels_up", helper -> {
            ServerPlayer player = CastingGameTests.caster(helper, TestSpells.SELF_A);
            int needed = MagicProgress.requiredProficiency(1);
            MagicData.update(player, data -> data.withProgress(1, needed - 2));

            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.SUCCESS, "successful cast");
            MagicData afterFirst = MagicData.of(player);
            helper.assertValueEqual(afterFirst.level(), 2, "leveled up to 2");
            helper.assertTrue(afterFirst.proficiency() > 0, "overflow proficiency carried over");
            helper.assertValueEqual(TalentProgress.remainingPoints(afterFirst, TalentTreeManager.current()), 1, "gained 1 talent point");

            // Rejected cast on cooldown must not grant proficiency.
            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.ON_COOLDOWN, "rejected cast");
            helper.assertValueEqual(MagicData.of(player), afterFirst, "data unchanged on failure");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/talent_allocation_validation_and_respawn_persistence", helper -> {
            TalentTree tree = TalentTreeManager.current();
            helper.assertTrue(!tree.isEmpty(), "default talent tree loaded");
            Identifier rootId = TcMagic.id("arcane_awakening");
            Identifier childId = TcMagic.id("potency_1");

            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            // At level 1 (0 points), allocation is rejected.
            helper.assertFalse(TalentProgress.allocate(player, rootId, tree), "cannot allocate with 0 points");

            TalentProgress.setLevel(player, 2, tree);
            // Child node without root allocated is rejected.
            helper.assertFalse(TalentProgress.allocate(player, childId, tree), "cannot allocate without prerequisite");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player), tree), 1, "points unchanged");

            // Allocate root succeeds and raises attributes immediately.
            helper.assertTrue(TalentProgress.allocate(player, rootId, tree), "allocate root");
            double expectedPower = 1.05;
            helper.assertTrue(Math.abs(player.getAttributeValue(MagicAttributes.SPELL_POWER) - expectedPower) < 1.0E-4,
                    "spell power boosted after allocation");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player), tree), 0, "point spent");

            // Survives death and respawn with modifiers active.
            ServerPlayer respawned = TestPlayers.dieAndRespawn(helper, player);
            helper.assertValueEqual(MagicData.of(respawned).talents(), List.of(rootId), "talents copied across death");
            helper.assertTrue(Math.abs(respawned.getAttributeValue(MagicAttributes.SPELL_POWER) - expectedPower) < 1.0E-4,
                    "spell power modifier reapplied after respawn");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/invalid_node_refund_and_level_demotion", helper -> {
            Identifier keepId = TcMagic.id("keep_node");
            Identifier dropId = TcMagic.id("drop_node");
            TalentTree original = new TalentTree(List.of(
                    new TalentNode(keepId, "keep", "", 0, 0, 1, List.of(),
                            List.of(new TalentNode.ModifierSpec(TcMagic.id("spell_power"), 0.2, AttributeModifier.Operation.ADD_VALUE)),
                            Optional.empty()),
                    new TalentNode(dropId, "drop", "", 50, 0, 1, List.of(),
                            List.of(new TalentNode.ModifierSpec(TcMagic.id("cast_range"), 0.3, AttributeModifier.Operation.ADD_VALUE)),
                            Optional.empty())));
            TalentTree shrunk = new TalentTree(List.of(original.node(keepId).orElseThrow()));

            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            TalentProgress.setLevel(player, 4, original);
            TalentProgress.allocate(player, keepId, original);
            TalentProgress.allocate(player, dropId, original);
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player), original), 1, "spent 2 of 3 points");

            // Removing dropId from the datapack refunds its point and removes its attribute modifier.
            TalentProgress.reconcile(player, shrunk);
            helper.assertValueEqual(MagicData.of(player).talents(), List.of(keepId), "removed node pruned");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player), shrunk), 2, "point refunded");
            helper.assertTrue(Math.abs(player.getAttributeValue(MagicAttributes.CAST_RANGE) - 1.0) < 1.0E-4, "removed modifier cleared");
            helper.assertTrue(Math.abs(player.getAttributeValue(MagicAttributes.SPELL_POWER) - 1.2) < 1.0E-4, "kept modifier intact");

            // Demoting player to level 1 (0 total points) resets all talents.
            TalentProgress.setLevel(player, 1, shrunk);
            helper.assertValueEqual(MagicData.of(player).talents(), List.of(), "talents reset on demotion");
            helper.assertTrue(Math.abs(player.getAttributeValue(MagicAttributes.SPELL_POWER) - 1.0) < 1.0E-4, "spell power restored");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/admin_commands_and_permissions", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            TalentTree tree = TalentTreeManager.current();
            Identifier rootId = TcMagic.id("arcane_awakening");

            // Non-admin cannot execute progression commands.
            run(helper, player.createCommandSourceStack(), "tcmagic progress setlevel " + player.getScoreboardName() + " 10");
            helper.assertValueEqual(MagicData.of(player).level(), 1, "non-admin setlevel refused");

            // Admin sets level to 10 (9 total points).
            run(helper, admin(helper), "tcmagic progress setlevel " + player.getScoreboardName() + " 10");
            helper.assertValueEqual(MagicData.of(player).level(), 10, "level set to 10");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player), tree), 9, "9 talent points at level 10");

            helper.assertTrue(TalentProgress.allocate(player, rootId, tree), "allocate root");
            helper.assertTrue(player.getAttributeValue(MagicAttributes.SPELL_POWER) > 1.0, "attribute boosted");

            // Non-admin cannot reset talents.
            run(helper, player.createCommandSourceStack(), "tcmagic talent reset " + player.getScoreboardName());
            helper.assertValueEqual(MagicData.of(player).talents(), List.of(rootId), "non-admin reset refused");

            // Admin resets talents, refunding points and restoring base attribute values.
            run(helper, admin(helper), "tcmagic talent reset " + player.getScoreboardName());
            helper.assertValueEqual(MagicData.of(player).talents(), List.of(), "talents cleared");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player), tree), 9, "all 9 points restored");
            helper.assertTrue(Math.abs(player.getAttributeValue(MagicAttributes.SPELL_POWER) - 1.0) < 1.0E-4, "base attribute restored");
            helper.succeed();
        });
    }

    private static CommandSourceStack admin(GameTestHelper helper) {
        return helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
    }

    private static void run(GameTestHelper helper, CommandSourceStack source, String command) {
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
    }
}
