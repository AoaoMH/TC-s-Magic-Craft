package tc.magiccraft.core.cast;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import tc.magiccraft.content.wizarding.WizardingSpells;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.StatModifier;

class SpellCastingTest {
    @Test
    void glyphCountScalesWithBaseCooldownAndClampsBetweenFourAndTwentyFour() {
        assertEquals(4, SpellCasting.glyphCount(0.0));
        assertEquals(5, SpellCasting.glyphCount(1.0));
        assertEquals(16, SpellCasting.glyphCount(12.0));
        assertEquals(24, SpellCasting.glyphCount(60.0));
        assertEquals(5, SpellCasting.glyphCount(WizardingSpells.get(WizardingSpells.LUMOS).defaults().get(SpellStat.COOLDOWN)));
    }

    @Test
    void glyphCountIgnoresCooldownReductionAndTalentModifiers() {
        Spell lumos = WizardingSpells.get(WizardingSpells.LUMOS);
        SpellValues reduced = lumos.defaults().resolve(
                List.of(new StatModifier(SpellStat.COOLDOWN.id(), -0.5, 0.0)),
                new AttributeFactors(1.0, 0.5, 1.0, 1.0, 1.0));

        assertEquals(0.25, reduced.get(SpellStat.COOLDOWN), 1.0E-9);
        assertEquals(5, SpellCasting.glyphCount(lumos.defaults().get(SpellStat.COOLDOWN)));
    }
}
