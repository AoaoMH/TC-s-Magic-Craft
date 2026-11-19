package tc.magiccraft.core.spell;

import net.minecraft.util.Mth;

/**
 * The magic attribute values of one caster at one moment, detached from the entity so that spell
 * numbers can be calculated the same way on the server, in the UI and in unit tests.
 */
public record AttributeFactors(
        double spellPower,
        double cooldownReduction,
        double castRange,
        double effectDuration,
        double effectArea) {
    public static final double MAX_COOLDOWN_REDUCTION = 0.5;
    public static final AttributeFactors NEUTRAL = new AttributeFactors(1.0, 0.0, 1.0, 1.0, 1.0);

    /** The number a stat with the given scaling is multiplied by. */
    public double multiplier(SpellStat.Scaling scaling) {
        return switch (scaling) {
            case NONE -> 1.0;
            case SPELL_POWER -> Math.max(0.0, spellPower);
            case COOLDOWN_REDUCTION -> 1.0 - Mth.clamp(cooldownReduction, 0.0, MAX_COOLDOWN_REDUCTION);
            case CAST_RANGE -> Math.max(0.0, castRange);
            case EFFECT_DURATION -> Math.max(0.0, effectDuration);
            case EFFECT_AREA -> Math.max(0.0, effectArea);
        };
    }

    /** Scales a damage or healing amount that is not a declared stat, such as a basic attack. */
    public double scaleDamage(double amount) {
        return amount * multiplier(SpellStat.Scaling.SPELL_POWER);
    }
}
