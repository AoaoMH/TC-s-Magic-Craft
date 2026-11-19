package tc.magiccraft.gametest;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.effect.SpellMarks;

/** End-to-end tests for transient entity spell marks and event handler dispatch. */
final class SpellMarksGameTests {
    private static final Identifier TEST_FALL_AMPLIFIER = TcMagic.id("test_fall_amplifier");

    private SpellMarksGameTests() {
    }

    static void register() {
        SpellMarks.registerFallHandler(TEST_FALL_AMPLIFIER, (event, entry) ->
                event.setDamageMultiplier((float) (event.getDamageMultiplier() * entry.value())));

        TcMagicGameTests.test("spell_marks/fall_damage_scaled_while_active_and_restored_after_expiry", helper -> {
            ServerPlayer caster = TestPlayers.spawn(helper, 0.5, 0, 0.5);
            Cow marked = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 0, 0.5));
            marked.setNoGravity(true);
            Cow unmarked = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 0, 2.5));
            unmarked.setNoGravity(true);

            SpellMarks.apply(marked, TEST_FALL_AMPLIFIER, 5, 2.0, caster);
            marked.causeFallDamage(6.0, 1.0F, marked.damageSources().fall());
            unmarked.causeFallDamage(6.0, 1.0F, unmarked.damageSources().fall());

            helper.assertValueEqual(marked.getMaxHealth() - marked.getHealth(), 6.0F, "marked fall damage scaled 2x");
            helper.assertValueEqual(unmarked.getMaxHealth() - unmarked.getHealth(), 3.0F, "unmarked normal fall damage");

            helper.runAfterDelay(21, () -> {
                helper.assertTrue(SpellMarks.get(marked, TEST_FALL_AMPLIFIER).isEmpty(), "mark expired");
                marked.setHealth(marked.getMaxHealth());
                marked.causeFallDamage(6.0, 1.0F, marked.damageSources().fall());
                helper.assertValueEqual(marked.getMaxHealth() - marked.getHealth(), 3.0F, "fall damage back to normal after expiry");
                helper.succeed();
            });
        });
    }
}
