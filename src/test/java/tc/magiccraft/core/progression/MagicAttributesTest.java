package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.spell.SpellValues;

class MagicAttributesTest {
    @Test
    void spellPowerExtendsDuration() {
        SpellValues base = SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);
        SpellValues scaled = MagicAttributes.applyFactors(base, 1.5, 0.0, 1.0, 1.0);

        assertEquals(90, scaled.durationTicks());
        assertEquals(4.5, SpellValues.toSeconds(scaled.durationTicks()), 1.0E-6);
    }

    @Test
    void cooldownReductionScalesAndCapsAtFiftyPercent() {
        SpellValues base = SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);

        SpellValues cdr20 = MagicAttributes.applyFactors(base, 1.0, 0.2, 1.0, 1.0);
        assertEquals(160, cdr20.cooldownTicks());
        assertEquals(8.0, SpellValues.toSeconds(cdr20.cooldownTicks()), 1.0E-6);

        SpellValues cdr80 = MagicAttributes.applyFactors(base, 1.0, 0.8, 1.0, 1.0);
        assertEquals(100, cdr80.cooldownTicks());
        assertEquals(5.0, SpellValues.toSeconds(cdr80.cooldownTicks()), 1.0E-6);
    }

    @Test
    void castRangeAndProficiencyGainMultiplyNonZeroValues() {
        SpellValues base = SpellValues.ofSeconds(6.0, 16.0, 0.0, 10);
        SpellValues scaled = MagicAttributes.applyFactors(base, 1.5, 0.0, 2.0, 1.5);

        assertEquals(32.0, scaled.range(), 1.0E-6);
        assertEquals(0, scaled.durationTicks());
        assertEquals(15, scaled.proficiency());
    }
}
