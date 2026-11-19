package tc.magiccraft.core.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import tc.magiccraft.TcMagic;

class SpellValuesTest {
    private static final SpellStat BOUNCES = new SpellStat(TcMagic.id("bounces"), SpellStat.Scaling.NONE, SpellStat.Format.COUNT);

    @Test
    void legacyFactoriesKeepTheirAccessors() {
        SpellValues values = SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);

        assertEquals(200, values.cooldownTicks());
        assertEquals(24.0, values.range());
        assertEquals(60, values.durationTicks());
        assertEquals(10, values.proficiency());
        assertEquals(values, new SpellValues(200, 24.0, 60, 10));
    }

    @Test
    void legacyFactoriesDeclareOnlyTheStatsInUse() {
        SpellValues values = SpellValues.ofSeconds(3.0, 0.0, 0.0, 10);

        assertEquals(List.of(SpellStat.COOLDOWN), List.copyOf(values.stats().keySet()));
        assertEquals(0.0, values.range());
        assertEquals(0, values.durationTicks());
    }

    @Test
    void undeclaredStatsReadAsZero() {
        SpellValues values = SpellValues.builder().cooldown(4.0).build();

        assertEquals(0.0, values.power());
        assertEquals(0.0, values.radius());
        assertEquals(0.0, values.get(BOUNCES));
        assertFalse(values.declares(SpellStat.POWER.id()));
    }

    @Test
    void builderDeclaresCommonAndExtraStatsInOrder() {
        SpellValues values = SpellValues.builder()
                .cooldown(8.0).range(20.0).scaledPower(5.0).radius(5.0).stat(BOUNCES, 2.0).proficiency(10).build();

        assertEquals(5.0, values.power());
        assertEquals(5.0, values.radius());
        assertEquals(2.0, values.get(BOUNCES));
        assertEquals(10, values.proficiency());
        assertTrue(values.declares(BOUNCES.id()));
        assertEquals(
                List.of("cooldown", "range", "power", "radius", "bounces"),
                values.stats().keySet().stream().map(stat -> stat.id().getPath()).toList());
    }

    @Test
    void statIsFoundByIdWhateverItsScalingOrFormat() {
        SpellValues values = SpellValues.builder().power(3.0, SpellStat.Format.COUNT).build();

        assertEquals(3.0, values.get(SpellStat.POWER));
        assertEquals(3.0, values.get(SpellStat.POWER.scaledBy(SpellStat.Scaling.SPELL_POWER)));
    }

    @Test
    void rejectsTheSameStatDeclaredTwice() {
        Map<SpellStat, Double> stats = new LinkedHashMap<>();
        stats.put(SpellStat.POWER, 1.0);
        stats.put(SpellStat.POWER.scaledBy(SpellStat.Scaling.SPELL_POWER), 2.0);

        assertThrows(IllegalArgumentException.class, () -> new SpellValues(stats, 0));
    }

    @Test
    void talentAdditionsApplyBeforeMultipliersAndBeforeAttributes() {
        SpellValues base = SpellValues.builder().cooldown(6.0).duration(8.0).build();
        AttributeFactors longer = new AttributeFactors(1.0, 0.0, 1.0, 1.5, 1.0);

        SpellValues added = base.resolve(List.of(StatModifier.add(SpellStat.DURATION, 2.0)), longer);
        assertEquals(15.0, added.get(SpellStat.DURATION), 1.0E-9);

        SpellValues both = base.resolve(
                List.of(StatModifier.multiply(SpellStat.DURATION, 0.5), StatModifier.add(SpellStat.DURATION, 2.0)),
                AttributeFactors.NEUTRAL);
        assertEquals(15.0, both.get(SpellStat.DURATION), 1.0E-9);
    }

    @Test
    void multipliersOfSeveralTalentsAddUp() {
        SpellValues base = SpellValues.builder().stat(BOUNCES, 10.0).build();

        SpellValues resolved = base.resolve(
                List.of(StatModifier.multiply(BOUNCES, 0.3), StatModifier.multiply(BOUNCES, 0.3)), AttributeFactors.NEUTRAL);

        assertEquals(16.0, resolved.get(BOUNCES), 1.0E-9);
    }

    @Test
    void modifiersOnlyTouchTheirOwnStat() {
        SpellValues base = SpellValues.builder().cooldown(6.0).range(16.0).build();

        SpellValues resolved = base.resolve(List.of(StatModifier.add(SpellStat.COOLDOWN, -1.0)), AttributeFactors.NEUTRAL);

        assertEquals(5.0, resolved.get(SpellStat.COOLDOWN), 1.0E-9);
        assertEquals(16.0, resolved.range(), 1.0E-9);
    }

    @Test
    void modifiersForUndeclaredStatsAreIgnored() {
        SpellValues base = SpellValues.builder().cooldown(6.0).build();

        SpellValues resolved = base.resolve(List.of(StatModifier.add(SpellStat.POWER, 4.0)), AttributeFactors.NEUTRAL);

        assertEquals(base, resolved);
    }

    @Test
    void cooldownNeverDropsBelowTheMinimumAndNothingGoesNegative() {
        SpellValues base = SpellValues.builder().cooldown(1.0).range(4.0).build();

        SpellValues resolved = base.resolve(
                List.of(StatModifier.add(SpellStat.COOLDOWN, -5.0), StatModifier.add(SpellStat.RANGE, -10.0)),
                AttributeFactors.NEUTRAL);

        assertEquals(SpellValues.MIN_COOLDOWN_SECONDS, resolved.get(SpellStat.COOLDOWN), 1.0E-9);
        assertEquals(5, resolved.cooldownTicks());
        assertEquals(0.0, resolved.range(), 1.0E-9);
    }

    @Test
    void resolvingKeepsProficiencyAndDeclarations() {
        SpellValues base = SpellValues.builder().cooldown(4.0).scaledPower(5.0).proficiency(12).build();

        SpellValues resolved = base.resolve(List.of(), new AttributeFactors(2.0, 0.0, 1.0, 1.0, 1.0));

        assertEquals(12, resolved.proficiency());
        assertEquals(base.stats().keySet(), resolved.stats().keySet());
    }
}
