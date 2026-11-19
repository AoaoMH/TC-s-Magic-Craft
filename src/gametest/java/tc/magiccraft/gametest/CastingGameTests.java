package tc.magiccraft.gametest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import tc.magiccraft.TcMagic;
import tc.magiccraft.content.wizarding.WandCores;
import tc.magiccraft.content.wizarding.WizardingItems;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.cast.CastResult;
import tc.magiccraft.core.cast.SpellCasting;
import tc.magiccraft.core.item.WandBasicAttack;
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
        TcMagicGameTests.test("basic_attack/troll_whisker_splashes_nearby_targets", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            var crit = caster.getAttribute(MagicAttributes.CRIT_CHANCE);
            crit.setBaseValue(0.0);
            crit.addTransientModifier(new AttributeModifier(TcMagic.id("test_no_crit"), -1.0, AttributeModifier.Operation.ADD_VALUE));
            caster.setItemInHand(InteractionHand.MAIN_HAND, WizardingItems.wandStack(WizardingItems.NOVICE_WAND.get(), WandCores.TROLL_WHISKER));
            caster.doTick();

            Creeper primary = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.5, 0, 0.5));
            Creeper nearbyOne = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.5, 0, 1.5));
            Creeper nearbyTwo = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.5, 0, -0.5));
            Creeper tooFar = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(8.5, 0, 0.5));
            for (Creeper mob : new Creeper[] {primary, nearbyOne, nearbyTwo, tooFar}) {
                mob.setNoGravity(true);
            }
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, primary.getBoundingBox().getCenter());

            helper.assertValueEqual(SpellCasting.castBasic(caster), CastResult.SUCCESS, "troll whisker splash cast");
            helper.assertTrue(Math.abs((primary.getMaxHealth() - primary.getHealth()) - 4.5F) < 1.0E-3, "primary takes full 4.5 damage");
            helper.assertTrue(Math.abs((nearbyOne.getMaxHealth() - nearbyOne.getHealth()) - 2.25F) < 1.0E-3, "nearby target 1 takes half 2.25 splash damage");
            helper.assertTrue(Math.abs((nearbyTwo.getMaxHealth() - nearbyTwo.getHealth()) - 2.25F) < 1.0E-3, "nearby target 2 takes half 2.25 splash damage");
            helper.assertValueEqual(tooFar.getHealth(), tooFar.getMaxHealth(), "target beyond 2 blocks is spared");
            helper.succeed();
        });
        TcMagicGameTests.test("basic_attack/binds_to_hotbar_and_right_slots_and_casts", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            TestPlayers.holdWand(caster);

            helper.assertTrue(
                    SpellSelection.bind(caster, SpellSlot.HOTBAR_1, Optional.of(WandBasicAttack.ID)),
                    "basic attack can be bound to hotbar without learning");
            helper.assertTrue(
                    SpellSelection.bind(caster, SpellSlot.RIGHT, Optional.of(WandBasicAttack.ID)),
                    "basic attack can be bound to right click without learning");
            helper.assertValueEqual(
                    MagicData.of(caster).spellIn(SpellSlot.HOTBAR_1),
                    Optional.of(WandBasicAttack.ID),
                    "hotbar 1 holds basic attack");

            Creeper target = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(5.5, 0, 0.5));
            target.setNoGravity(true);
            caster.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());

            helper.assertValueEqual(SpellCasting.castSlot(caster, SpellSlot.HOTBAR_1), CastResult.SUCCESS, "hotbar basic attack cast");
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "target took damage from hotbar basic attack");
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
