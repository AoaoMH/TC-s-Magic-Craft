package tc.magiccraft.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.neoforge.common.PercentageAttribute;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicAttributes;
import tc.magiccraft.core.spell.AttributeFactors;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellValues;

class MagicAttributesTest {
    private static final Map<Holder<Attribute>, Double> BASE_VALUES = Map.of(
            MagicAttributes.SPELL_POWER, 1.0,
            MagicAttributes.COOLDOWN_REDUCTION, 0.0,
            MagicAttributes.CAST_RANGE, 1.0,
            MagicAttributes.EFFECT_DURATION, 1.0,
            MagicAttributes.EFFECT_AREA, 1.0,
            MagicAttributes.CRIT_CHANCE, 0.05);

    @Test
    void sixAttributesAreAttachedToPlayersWithTheirBaseValues() {
        AttributeSupplier player = DefaultAttributes.getSupplier(EntityType.PLAYER);

        assertEquals(6, MagicAttributes.ALL.size());
        assertEquals(BASE_VALUES.keySet(), Set.copyOf(MagicAttributes.ALL));
        for (Holder<Attribute> attribute : MagicAttributes.ALL) {
            assertTrue(player.hasAttribute(attribute), attribute + " is attached to players");
            assertEquals(BASE_VALUES.get(attribute), player.getBaseValue(attribute), 1.0E-9, attribute.toString());
        }
    }

    @Test
    void proficiencyGainIsGone() {
        assertTrue(BuiltInRegistries.ATTRIBUTE.get(TcMagic.id("proficiency_gain")).isEmpty());
    }

    @Test
    void fractionsAreShownAsPercentages() {
        assertInstanceOf(PercentageAttribute.class, MagicAttributes.COOLDOWN_REDUCTION.get());
        assertInstanceOf(PercentageAttribute.class, MagicAttributes.CRIT_CHANCE.get());
    }

    @Test
    void spellPowerRaisesSpellDamage() {
        SpellValues incendio = SpellValues.builder().cooldown(4.0).range(24.0).duration(4.0).scaledPower(5.0).build();

        assertEquals(7.5, incendio.resolve(List.of(), withSpellPower(1.5)).power(), 1.0E-9);
    }

    @Test
    void spellPowerRaisesBasicAttackDamage() {
        assertEquals(4.0, withSpellPower(2.0).scaleDamage(2.0), 1.0E-9);
    }

    @Test
    void spellPowerRaisesHealing() {
        SpellValues episkey = SpellValues.builder().cooldown(20.0).scaledPower(6.0).build();

        assertEquals(9.0, episkey.resolve(List.of(), withSpellPower(1.5)).power(), 1.0E-9);
    }

    @Test
    void spellPowerLeavesDurationAndUnscaledPowerAlone() {
        SpellValues stupefy = SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);
        SpellValues conjureStone = SpellValues.builder().cooldown(4.0).power(3.0, SpellStat.Format.COUNT).build();

        assertEquals(60, stupefy.resolve(List.of(), withSpellPower(1.5)).durationTicks());
        assertEquals(3.0, conjureStone.resolve(List.of(), withSpellPower(1.5)).power(), 1.0E-9);
    }

    @Test
    void effectDurationExtendsDuration() {
        SpellValues stupefy = SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);
        SpellValues resolved = stupefy.resolve(List.of(), new AttributeFactors(1.0, 0.0, 1.0, 1.5, 1.0));

        assertEquals(90, resolved.durationTicks());
        assertEquals(4.5, resolved.get(SpellStat.DURATION), 1.0E-9);
    }

    @Test
    void effectAreaWidensRadius() {
        SpellValues bombarda = SpellValues.builder().cooldown(12.0).range(24.0).scaledPower(8.0).radius(3.0).build();

        assertEquals(4.5, bombarda.resolve(List.of(), new AttributeFactors(1.0, 0.0, 1.0, 1.0, 1.5)).radius(), 1.0E-9);
    }

    @Test
    void castRangeExtendsRange() {
        SpellValues accio = SpellValues.ofSeconds(3.0, 16.0, 0.0, 10);

        assertEquals(32.0, accio.resolve(List.of(), new AttributeFactors(1.0, 0.0, 2.0, 1.0, 1.0)).range(), 1.0E-9);
    }

    @Test
    void cooldownReductionScalesAndCapsAtFiftyPercent() {
        SpellValues base = SpellValues.ofSeconds(10.0, 24.0, 3.0, 10);

        SpellValues reducedByFifth = base.resolve(List.of(), new AttributeFactors(1.0, 0.2, 1.0, 1.0, 1.0));
        assertEquals(160, reducedByFifth.cooldownTicks());
        assertEquals(8.0, reducedByFifth.get(SpellStat.COOLDOWN), 1.0E-9);

        SpellValues capped = base.resolve(List.of(), new AttributeFactors(1.0, 0.8, 1.0, 1.0, 1.0));
        assertEquals(100, capped.cooldownTicks());
        assertEquals(5.0, capped.get(SpellStat.COOLDOWN), 1.0E-9);
    }

    @Test
    void attributesNeverChangeProficiency() {
        SpellValues base = SpellValues.ofSeconds(6.0, 16.0, 0.0, 10);

        assertEquals(10, base.resolve(List.of(), new AttributeFactors(3.0, 0.5, 3.0, 3.0, 3.0)).proficiency());
    }

    private static AttributeFactors withSpellPower(double spellPower) {
        return new AttributeFactors(spellPower, 0.0, 1.0, 1.0, 1.0);
    }
}
