package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.player.MagicData;
import tc.magiccraft.core.player.SpellLearning;
import tc.magiccraft.core.progression.MagicProgress;
import tc.magiccraft.core.progression.SpellTalents;
import tc.magiccraft.core.progression.SpellTalentsManager;
import tc.magiccraft.core.progression.TalentProgress;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.StatModifier;

/** End-to-end progression, attribute scaling, per-spell talent validation, and admin commands. */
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
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.EFFECT_DURATION), MagicAttributes.DEFAULT_EFFECT_DURATION, "default effect duration");
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.EFFECT_AREA), MagicAttributes.DEFAULT_EFFECT_AREA, "default effect area");
            helper.assertValueEqual(player.getAttributeValue(MagicAttributes.CRIT_CHANCE), MagicAttributes.DEFAULT_CRIT_CHANCE, "default crit chance");
            helper.assertValueEqual(
                    query(helper, "attribute " + player.getScoreboardName() + " tcmagic:effect_area get 100"), 100, "attribute command reads effect area");
            helper.assertValueEqual(
                    query(helper, "attribute " + player.getScoreboardName() + " tcmagic:crit_chance get 100"), 5, "attribute command reads crit chance");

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
            helper.assertValueEqual(afterFirst.proficiency(), 8, "the spell's 10 proficiency, minus the 2 that were missing");
            helper.assertValueEqual(TalentProgress.remainingPoints(afterFirst), 2, "one talent point per level");

            // Proficiency is the same whatever the caster's attributes are.
            run(helper, admin(helper), "attribute " + player.getScoreboardName() + " tcmagic:spell_power base set 3.0");
            MagicData.update(player, data -> data.withCooldown(TestSpells.SELF_A, 0L, 0L));
            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.SUCCESS, "cast with raised spell power");
            helper.assertValueEqual(MagicData.of(player).proficiency(), 18, "still 10 proficiency per cast");
            MagicData afterSecond = MagicData.of(player);

            // Rejected cast on cooldown must not grant proficiency.
            helper.assertValueEqual(SpellCasting.cast(player, TestSpells.SELF_A), CastResult.ON_COOLDOWN, "rejected cast");
            helper.assertValueEqual(MagicData.of(player), afterSecond, "data unchanged on failure");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/datapack_reload_rejects_invalid_and_logs_error", TcMagicGameTests.Environment.DATAPACK_RELOAD, helper -> {
            List<String> capturedErrors = new ArrayList<>();
            Logger coreLogger = (Logger) LogManager.getLogger(TcMagic.LOGGER.getName());
            AbstractAppender appender = new AbstractAppender("tcmagic_gametest_reload_errors", null, null, false, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent event) {
                    if (event.getLevel().isMoreSpecificThan(Level.ERROR)) {
                        capturedErrors.add(event.getMessage().getFormattedMessage());
                    }
                }
            };
            appender.start();
            coreLogger.addAppender(appender);
            try {
                run(helper, admin(helper), "reload");
            } finally {
                coreLogger.removeAppender(appender);
                appender.stop();
            }

            helper.assertTrue(SpellTalentsManager.get(TestSpells.SELF_A).isEmpty(), "invalid 9-level spell has no talents");
            helper.assertTrue(SpellTalentsManager.get(TestSpells.CHANNEL).isPresent(), "valid 10-level spell loaded");
            long matchingErrors = capturedErrors.stream()
                    .filter(message -> message.contains(TestSpells.SELF_A.toString()))
                    .count();
            helper.assertValueEqual(matchingErrors, 1L, "exactly one error logged for invalid spell definition");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/spell_talent_unlock_exclusion_and_forget_refund", helper -> {
            helper.assertTrue(SpellTalentsManager.get(TestSpells.CHANNEL).isPresent(), "channel talents loaded");
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);

            helper.assertFalse(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "duration_1"), "cannot unlock unlearned spell");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 1, "points unchanged for unlearned");

            SpellLearning.learn(player, TestSpells.CHANNEL);
            TalentProgress.setLevel(player, 3);
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 3, "3 points at level 3");

            helper.assertFalse(TalentProgress.unlock(player, TestSpells.CHANNEL, 3, "combat_3"), "cannot skip level 1");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "duration_1"), "unlock level 1");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 2, "spent 1 point");

            helper.assertFalse(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "cooldown_1"), "same-level options are mutually exclusive");
            helper.assertValueEqual(MagicData.of(player).talentsFor(TestSpells.CHANNEL), List.of("duration_1"), "level 1 choice preserved");

            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 2, "duration_2"), "unlock level 2");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 3, "combat_3"), "unlock level 3");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 0, "all 3 points spent");
            helper.assertFalse(TalentProgress.unlock(player, TestSpells.CHANNEL, 4, "duration_4"), "cannot unlock with 0 points");

            ServerPlayer respawned = TestPlayers.dieAndRespawn(helper, player);
            helper.assertValueEqual(
                    MagicData.of(respawned).talentsFor(TestSpells.CHANNEL),
                    List.of("duration_1", "duration_2", "combat_3"),
                    "spell talents copied across death");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(respawned)), 0, "spent points unchanged after respawn");

            helper.assertTrue(SpellLearning.forget(respawned, TestSpells.CHANNEL), "forget channel");
            helper.assertValueEqual(MagicData.of(respawned).talentsFor(TestSpells.CHANNEL), List.of(), "talents cleared when forgetting spell");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(respawned)), 3, "forgetting spell refunds spent points");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/reconcile_refunds_invalid_and_removed_talents", helper -> {
            SpellTalents originalChannel = buildSimpleTrack("old_");
            SpellTalents originalSelf = buildSimpleTrack("self_");
            Map<Identifier, SpellTalents> originalMap = Map.of(
                    TestSpells.CHANNEL, originalChannel,
                    TestSpells.SELF_A, originalSelf);
            Map<Identifier, SpellTalents> updatedMap = Map.of(
                    TestSpells.CHANNEL, buildShiftedLevel3Track("old_"));

            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            SpellLearning.learn(player, TestSpells.CHANNEL);
            SpellLearning.learn(player, TestSpells.SELF_A);
            TalentProgress.setLevel(player, 8, originalMap);

            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "old_1a", originalMap), "channel lv1");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 2, "old_2", originalMap), "channel lv2");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 3, "old_3a", originalMap), "channel lv3");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 4, "old_4a", originalMap), "channel lv4");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.SELF_A, 1, "self_1a", originalMap), "self lv1");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.SELF_A, 2, "self_2", originalMap), "self lv2");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 2, "spent 6 of 8 points");

            TalentProgress.reconcile(player, updatedMap);
            helper.assertValueEqual(MagicData.of(player).talentsFor(TestSpells.SELF_A), List.of(), "removed spell talents cleared");
            helper.assertValueEqual(
                    MagicData.of(player).talentsFor(TestSpells.CHANNEL),
                    List.of("old_1a", "old_2"),
                    "truncated from first invalid level onward");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 6, "4 points refunded");

            TalentProgress.setLevel(player, 1, updatedMap);
            helper.assertValueEqual(MagicData.of(player).talentsFor(TestSpells.CHANNEL), List.of(), "demotion clears exceeding selections");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 1, "level 1 has 1 remaining point");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/reset_single_spell_talents_survival_and_creative", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            SpellLearning.learn(player, TestSpells.CHANNEL);
            TalentProgress.setLevel(player, 4);
            player.giveExperienceLevels(1);

            helper.assertValueEqual(
                    TalentProgress.resetSpell(player, TestSpells.CHANNEL),
                    TalentProgress.ResetResult.NOTHING_TO_RESET,
                    "nothing to reset when no talents unlocked");
            helper.assertValueEqual(player.experienceLevel, 1, "xp unchanged when nothing to reset");

            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "duration_1"), "unlock lv1");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 2, "duration_2"), "unlock lv2");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 2, "2 points remaining");

            helper.assertValueEqual(
                    TalentProgress.resetSpell(player, TestSpells.CHANNEL),
                    TalentProgress.ResetResult.NOT_ENOUGH_XP,
                    "survival reset fails with 1 xp level");
            helper.assertValueEqual(MagicData.of(player).unlockedLevels(TestSpells.CHANNEL), 2, "talents unchanged on failure");
            helper.assertValueEqual(player.experienceLevel, 1, "xp unchanged on failure");

            player.giveExperienceLevels(4);
            helper.assertValueEqual(player.experienceLevel, 5, "player has 5 xp levels");
            helper.assertValueEqual(
                    TalentProgress.resetSpell(player, TestSpells.CHANNEL),
                    TalentProgress.ResetResult.SUCCESS,
                    "survival reset succeeds with enough xp");
            helper.assertValueEqual(MagicData.of(player).unlockedLevels(TestSpells.CHANNEL), 0, "talents cleared");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 4, "all 4 points refunded");
            helper.assertValueEqual(player.experienceLevel, 2, "3 xp levels consumed");

            player.setGameMode(GameType.CREATIVE);
            player.giveExperienceLevels(-1);
            helper.assertValueEqual(player.experienceLevel, 1, "1 xp level in creative");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "duration_1"), "unlock lv1 again");
            helper.assertValueEqual(
                    TalentProgress.resetSpell(player, TestSpells.CHANNEL),
                    TalentProgress.ResetResult.SUCCESS,
                    "creative reset succeeds without xp cost");
            helper.assertValueEqual(MagicData.of(player).unlockedLevels(TestSpells.CHANNEL), 0, "talents cleared in creative");
            helper.assertValueEqual(player.experienceLevel, 1, "creative reset costs no xp");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/talent_modifies_cast_values_and_tags", TcMagicGameTests.Environment.TALENT_OVERRIDE, 260, helper -> {
            Map<Identifier, SpellTalents> previousDefinitions = SpellTalentsManager.all();
            Map<Identifier, SpellTalents> customDefinitions = new LinkedHashMap<>(previousDefinitions);
            customDefinitions.put(WizardingSpells.WINGARDIUM_LEVIOSA, buildLevitationTestTrack());
            SpellTalentsManager.setAll(customDefinitions);
            helper.testInfo.addListener(new RestoreTalentsListener(previousDefinitions));

            for (int blockX = 0; blockX <= 6; blockX++) {
                for (int blockZ = 0; blockZ <= 3; blockZ++) {
                    helper.setBlock(new BlockPos(blockX, -1, blockZ), Blocks.STONE.defaultBlockState());
                }
            }

            ServerPlayer playerA = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            ServerPlayer playerB = TestPlayers.spawn(helper, 0.5, 0, 2.5);
            TestPlayers.holdWand(playerA);
            TestPlayers.holdWand(playerB);
            SpellLearning.learn(playerA, WizardingSpells.WINGARDIUM_LEVIOSA);
            SpellLearning.learn(playerA, WizardingSpells.STUPEFY);
            SpellLearning.learn(playerB, WizardingSpells.WINGARDIUM_LEVIOSA);
            TalentProgress.setLevel(playerA, 6);
            TalentProgress.setLevel(playerB, 6);

            Set<Identifier> baseTags = Set.of(SpellTags.CONTROL, SpellTags.UTILITY);
            helper.assertValueEqual(
                    TalentProgress.effectiveTags(playerA, WizardingSpells.WINGARDIUM_LEVIOSA),
                    baseTags,
                    "base tags before unlocking");

            helper.assertTrue(TalentProgress.unlock(playerA, WizardingSpells.WINGARDIUM_LEVIOSA, 1, "duration_1"), "A lv1");
            helper.assertTrue(TalentProgress.unlock(playerA, WizardingSpells.WINGARDIUM_LEVIOSA, 2, "range_2"), "A lv2");
            helper.assertTrue(TalentProgress.unlock(playerA, WizardingSpells.WINGARDIUM_LEVIOSA, 3, "heavy_fall"), "A lv3 heavy_fall");
            helper.assertValueEqual(
                    TalentProgress.effectiveTags(playerA, WizardingSpells.WINGARDIUM_LEVIOSA),
                    Set.of(SpellTags.CONTROL, SpellTags.UTILITY, SpellTags.COMBAT),
                    "heavy_fall appends combat tag for player A");
            helper.assertValueEqual(
                    TalentProgress.effectiveTags(playerB, WizardingSpells.WINGARDIUM_LEVIOSA),
                    baseTags,
                    "player A tag addition does not affect player B");

            helper.assertTrue(TalentProgress.unlock(playerB, WizardingSpells.WINGARDIUM_LEVIOSA, 1, "duration_1"), "B lv1");
            helper.assertTrue(TalentProgress.unlock(playerB, WizardingSpells.WINGARDIUM_LEVIOSA, 2, "range_2"), "B lv2");
            helper.assertTrue(TalentProgress.unlock(playerB, WizardingSpells.WINGARDIUM_LEVIOSA, 3, "soft_landing"), "B lv3 soft_landing");
            helper.assertValueEqual(
                    TalentProgress.effectiveTags(playerB, WizardingSpells.WINGARDIUM_LEVIOSA),
                    baseTags,
                    "soft_landing adds no extra tags");

            playerA.giveExperienceLevels(5);
            helper.assertValueEqual(
                    TalentProgress.resetSpell(playerA, WizardingSpells.WINGARDIUM_LEVIOSA),
                    TalentProgress.ResetResult.SUCCESS,
                    "player A resets levitation");
            helper.assertValueEqual(
                    TalentProgress.effectiveTags(playerA, WizardingSpells.WINGARDIUM_LEVIOSA),
                    baseTags,
                    "combat tag disappears after reset");

            helper.assertTrue(TalentProgress.unlock(playerA, WizardingSpells.WINGARDIUM_LEVIOSA, 1, "duration_1"), "A re-unlocks duration +2s");

            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 0, 2.5));
            zombie.setNoGravity(true);
            playerA.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.getBoundingBox().getCenter());
            helper.assertValueEqual(SpellCasting.cast(playerA, WizardingSpells.STUPEFY), CastResult.SUCCESS, "cast stupefy");

            helper.runAfterDelay(8, () -> {
                MobEffectInstance stunned = zombie.getEffect(MagicEffects.STUNNED);
                helper.assertTrue(stunned != null, "zombie stunned by stupefy");
                helper.assertTrue(stunned.getDuration() <= 60, "stupefy duration stays at base 3s (<= 60 ticks), got " + stunned.getDuration());

                Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(4.5, 0, 0.5));
                playerA.lookAt(EntityAnchorArgument.Anchor.EYES, pig.getBoundingBox().getCenter());
                helper.assertValueEqual(SpellCasting.cast(playerA, WizardingSpells.WINGARDIUM_LEVIOSA), CastResult.SUCCESS, "cast levitation");

                Optional<CastContext> activeContext = SpellCasting.activeContext(playerA, WizardingSpells.WINGARDIUM_LEVIOSA);
                helper.assertTrue(activeContext.isPresent(), "levitation session has active CastContext");
                helper.assertValueEqual(activeContext.get().values().durationTicks(), 200, "levitation max duration raised from 8s to 10s");

                helper.runAfterDelay(165, () -> {
                    helper.assertTrue(
                            SpellCasting.isActive(playerA, WizardingSpells.WINGARDIUM_LEVIOSA),
                            "levitation still active past base 160-tick duration");
                    helper.runAfterDelay(40, () -> {
                        helper.assertFalse(
                                SpellCasting.isActive(playerA, WizardingSpells.WINGARDIUM_LEVIOSA),
                                "levitation ends after extended 200-tick duration");
                        helper.succeed();
                    });
                });
            });
        });

        TcMagicGameTests.test("progression/admin_commands_and_permissions", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            SpellLearning.learn(player, TestSpells.CHANNEL);

            run(helper, player.createCommandSourceStack(), "tcmagic progress setlevel " + player.getScoreboardName() + " 10");
            helper.assertValueEqual(MagicData.of(player).level(), 1, "non-admin setlevel refused");

            run(helper, admin(helper), "tcmagic progress setlevel " + player.getScoreboardName() + " 10");
            helper.assertValueEqual(MagicData.of(player).level(), 10, "level set to 10");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 10, "10 talent points at level 10");

            unlockFirstSixChannelLevels(helper, player);
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 4, "spent 6 points");

            run(helper, player.createCommandSourceStack(), "tcmagic talent reset " + player.getScoreboardName());
            helper.assertValueEqual(MagicData.of(player).unlockedLevels(TestSpells.CHANNEL), 6, "non-admin reset refused");

            run(helper, admin(helper), "tcmagic talent reset " + player.getScoreboardName());
            helper.assertValueEqual(MagicData.of(player).spellTalents(), Map.of(), "talents cleared");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 10, "all 10 points restored");

            unlockFirstSixChannelLevels(helper, player);
            run(helper, admin(helper), "tcmagic progress setlevel " + player.getScoreboardName() + " 5");
            helper.assertValueEqual(MagicData.of(player).level(), 5, "level reduced to 5");
            helper.assertValueEqual(MagicData.of(player).spellTalents(), Map.of(), "talents cleared when budget drops below spent");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 5, "remaining points match level 5");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/legacy_defodio_talents_reconciled_on_login", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            SpellLearning.learn(player, WizardingSpells.DEFODIO);
            TalentProgress.setLevel(player, 10);
            MagicData.update(player, data -> data.withSpellTalents(
                    WizardingSpells.DEFODIO,
                    List.of("cooldown_1", "power_2", "excavate_3x3", "range_4", "power_5")));

            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));

            helper.assertValueEqual(MagicData.of(player).talentsFor(WizardingSpells.DEFODIO), List.of(), "legacy defodio talents truncated from lv1");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 10, "all talent points refunded");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/bonus_talent_points_budget_and_persistence", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            SpellLearning.learn(player, TestSpells.CHANNEL);
            SpellLearning.learn(player, TestSpells.SELF_A);

            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 1, "level 1 new player starts with 1 point");

            TalentProgress.setLevel(player, MagicProgress.MAX_LEVEL);
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 40, "level 40 without bonus has 40 points");

            MagicData.update(player, data -> data.withBonusTalentPoints(10));
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 50, "level 40 + 10 bonus has 50 points");

            // Verify bonus points survive single-spell reset, death/respawn, and relog.
            TalentProgress.setLevel(player, 10);
            MagicData.update(player, data -> data.withBonusTalentPoints(3));
            for (int lv = 1; lv <= 5; lv++) {
                String opt = switch (lv) {
                    case 1 -> "duration_1";
                    case 2 -> "duration_2";
                    case 3 -> "combat_3";
                    case 4 -> "duration_4";
                    default -> "duration_5";
                };
                helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, lv, opt), "unlock lv" + lv);
            }
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 8, "10 + 3 - 5 = 8 remaining");
            player.setGameMode(GameType.CREATIVE);
            helper.assertValueEqual(TalentProgress.resetSpell(player, TestSpells.CHANNEL), TalentProgress.ResetResult.SUCCESS, "reset single spell");
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), 3, "bonus points kept after spell reset");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 13, "total points remain 13");

            ServerPlayer respawned = TestPlayers.dieAndRespawn(helper, player);
            helper.assertValueEqual(MagicData.of(respawned).bonusTalentPoints(), 3, "bonus points kept after death");
            MagicData.update(respawned, data -> data.withBonusTalentPoints(4));
            ServerPlayer relogged = TestPlayers.relog(helper, respawned);
            helper.assertValueEqual(MagicData.of(relogged).bonusTalentPoints(), 4, "bonus points kept after relog");
            helper.succeed();
        });

        TcMagicGameTests.test("progression/admin_bonus_command_and_clamping", helper -> {
            ServerPlayer player = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            SpellLearning.learn(player, TestSpells.CHANNEL);
            SpellLearning.learn(player, TestSpells.SELF_A);
            TalentProgress.setLevel(player, 10);

            run(helper, player.createCommandSourceStack(), "tcmagic talent bonus " + player.getScoreboardName() + " 3");
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), 0, "non-admin bonus command refused");

            run(helper, admin(helper), "tcmagic talent bonus " + player.getScoreboardName() + " 3");
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), 3, "admin set bonus points to 3");
            helper.assertValueEqual(TalentProgress.totalPoints(MagicData.of(player)), 13, "total points = 10 + 3 = 13");

            int cap = MagicCore.SPELL_CONFIG.maxBonusTalentPoints();
            run(helper, admin(helper), "tcmagic talent bonus " + player.getScoreboardName() + " " + (cap + 25));
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), cap, "bonus points clamped to server cap");

            run(helper, admin(helper), "tcmagic talent bonus " + player.getScoreboardName() + " 2");
            unlockFirstSixChannelLevels(helper, player);
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 7, "duration_7"), "lv7");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 8, "cooldown_8"), "lv8");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 9, "duration_9"), "lv9");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 10, "capstone_a"), "lv10");
            // Also spend 2 points on Self A using the 2 bonus points (10 + 2 = 12 spent total).
            Map<Identifier, SpellTalents> defs = new LinkedHashMap<>(SpellTalentsManager.all());
            defs.put(TestSpells.SELF_A, buildSimpleTrack("self_"));
            SpellTalentsManager.setAll(defs);
            helper.testInfo.addListener(new RestoreTalentsListener(SpellTalentsManager.all()));
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.SELF_A, 1, "self_1a", defs), "self lv1");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.SELF_A, 2, "self_2", defs), "self lv2");
            helper.assertValueEqual(TalentProgress.spentPoints(MagicData.of(player)), 12, "12 points spent");

            run(helper, admin(helper), "tcmagic talent reset " + player.getScoreboardName());
            helper.assertValueEqual(MagicData.of(player).spellTalents(), Map.of(), "reset clears all talents");
            helper.assertValueEqual(MagicData.of(player).bonusTalentPoints(), 2, "reset keeps bonus points");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 12, "remaining equals 10 + 2");

            // Re-spend 12 points and lower level to 5 (total budget 5 + 2 = 7 < 12) -> clears all selections.
            unlockFirstSixChannelLevels(helper, player);
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 7, "duration_7"), "re-lv7");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 8, "cooldown_8"), "re-lv8");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 9, "duration_9"), "re-lv9");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 10, "capstone_a"), "re-lv10");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.SELF_A, 1, "self_1a", defs), "re-self lv1");
            helper.assertTrue(TalentProgress.unlock(player, TestSpells.SELF_A, 2, "self_2", defs), "re-self lv2");
            run(helper, admin(helper), "tcmagic progress setlevel " + player.getScoreboardName() + " 5");
            helper.assertValueEqual(MagicData.of(player).spellTalents(), Map.of(), "budget below 12 clears selections");
            helper.assertValueEqual(TalentProgress.remainingPoints(MagicData.of(player)), 7, "remaining equals 5 + 2 = 7");
            helper.succeed();
        });
    }

    private static void unlockFirstSixChannelLevels(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 1, "duration_1"), "lv1");
        helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 2, "duration_2"), "lv2");
        helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 3, "combat_3"), "lv3");
        helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 4, "duration_4"), "lv4");
        helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 5, "duration_5"), "lv5");
        helper.assertTrue(TalentProgress.unlock(player, TestSpells.CHANNEL, 6, "focus_6a"), "lv6");
    }

    private static SpellTalents buildSimpleTrack(String prefix) {
        List<SpellTalents.Level> levels = new ArrayList<>();
        for (int level = 1; level <= SpellTalents.LEVEL_COUNT; level++) {
            List<SpellTalents.Option> options = SpellTalents.expectedOptions(level) == 1
                    ? List.of(new SpellTalents.Option(prefix + level, List.of(StatModifier.add(SpellStat.DURATION, 0.5)), Optional.empty(), List.of()))
                    : List.of(
                            new SpellTalents.Option(prefix + level + "a", List.of(StatModifier.add(SpellStat.DURATION, 0.5)), Optional.empty(), List.of()),
                            new SpellTalents.Option(prefix + level + "b", List.of(StatModifier.add(SpellStat.COOLDOWN, -0.2)), Optional.empty(), List.of()));
            levels.add(new SpellTalents.Level(options));
        }
        return new SpellTalents(levels);
    }

    private static SpellTalents buildShiftedLevel3Track(String prefix) {
        List<SpellTalents.Level> levels = new ArrayList<>(buildSimpleTrack(prefix).levels());
        levels.set(2, new SpellTalents.Level(List.of(
                new SpellTalents.Option(prefix + "3a_replaced", List.of(StatModifier.add(SpellStat.DURATION, 0.5)), Optional.empty(), List.of()),
                new SpellTalents.Option(prefix + "3b_replaced", List.of(StatModifier.add(SpellStat.COOLDOWN, -0.2)), Optional.empty(), List.of()))));
        return new SpellTalents(levels);
    }

    private static SpellTalents buildLevitationTestTrack() {
        List<SpellTalents.Level> levels = new ArrayList<>();
        levels.add(new SpellTalents.Level(List.of(
                new SpellTalents.Option("duration_1", List.of(StatModifier.add(SpellStat.DURATION, 2.0)), Optional.empty(), List.of()),
                new SpellTalents.Option("cooldown_1", List.of(StatModifier.add(SpellStat.COOLDOWN, -1.0)), Optional.empty(), List.of()))));
        levels.add(new SpellTalents.Level(List.of(
                new SpellTalents.Option("range_2", List.of(StatModifier.add(SpellStat.RANGE, 4.0)), Optional.empty(), List.of()))));
        levels.add(new SpellTalents.Level(List.of(
                new SpellTalents.Option("heavy_fall", List.of(StatModifier.add(SpellStat.DURATION, 1.0)), Optional.empty(), List.of(SpellTags.COMBAT)),
                new SpellTalents.Option("soft_landing", List.of(StatModifier.add(SpellStat.COOLDOWN, -0.5)), Optional.empty(), List.of()))));
        for (int level = 4; level <= SpellTalents.LEVEL_COUNT; level++) {
            List<SpellTalents.Option> options = SpellTalents.expectedOptions(level) == 1
                    ? List.of(new SpellTalents.Option("opt_" + level, List.of(StatModifier.add(SpellStat.RANGE, 2.0)), Optional.empty(), List.of()))
                    : List.of(
                            new SpellTalents.Option("opt_" + level + "a", List.of(StatModifier.add(SpellStat.RANGE, 2.0)), Optional.empty(), List.of()),
                            new SpellTalents.Option("opt_" + level + "b", List.of(StatModifier.add(SpellStat.DURATION, 1.0)), Optional.empty(), List.of()));
            levels.add(new SpellTalents.Level(options));
        }
        return new SpellTalents(levels);
    }

    private static final class RestoreTalentsListener implements GameTestListener {
        private final Map<Identifier, SpellTalents> previous;

        private RestoreTalentsListener(Map<Identifier, SpellTalents> previous) {
            this.previous = previous;
        }

        @Override
        public void testStructureLoaded(GameTestInfo testInfo) {
        }

        @Override
        public void testPassed(GameTestInfo testInfo, GameTestRunner runner) {
            SpellTalentsManager.setAll(previous);
        }

        @Override
        public void testFailed(GameTestInfo testInfo, GameTestRunner runner) {
            SpellTalentsManager.setAll(previous);
        }

        @Override
        public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {
        }
    }

    private static CommandSourceStack admin(GameTestHelper helper) {
        return helper.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
    }

    private static void run(GameTestHelper helper, CommandSourceStack source, String command) {
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
    }

    /** Runs a command as an admin and returns its numeric result. */
    private static int query(GameTestHelper helper, String command) {
        try {
            return helper.getLevel().getServer().getCommands().getDispatcher().execute(command, admin(helper));
        } catch (CommandSyntaxException exception) {
            throw new IllegalStateException(command, exception);
        }
    }
}
