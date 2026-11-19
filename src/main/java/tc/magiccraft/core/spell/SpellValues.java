package tc.magiccraft.core.spell;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.resources.Identifier;

/**
 * The tunable numbers of a spell. The stats present here are the ones the spell declares: only
 * those get a config entry, can be changed by talents and are shown to players. Time stats are
 * held in seconds.
 *
 * @param stats       declared stats and their values, in declaration order
 * @param proficiency proficiency granted per successful cast
 */
public record SpellValues(Map<SpellStat, Double> stats, int proficiency) {
    public static final int TICKS_PER_SECOND = 20;
    /** Talents and attributes never shorten a cooldown below this. */
    public static final double MIN_COOLDOWN_SECONDS = 0.25;

    public SpellValues {
        Set<Identifier> seen = new HashSet<>();
        for (SpellStat stat : stats.keySet()) {
            if (!seen.add(stat.id())) {
                throw new IllegalArgumentException("Stat " + stat.id() + " is declared twice");
            }
        }
        stats = Collections.unmodifiableMap(new LinkedHashMap<>(stats));
    }

    /** Declares a cooldown, plus a range and a duration when they are above zero. */
    public SpellValues(int cooldownTicks, double range, int durationTicks, int proficiency) {
        this(ofCommon(toSeconds(cooldownTicks), range, toSeconds(durationTicks)), proficiency);
    }

    public static SpellValues ofSeconds(double cooldownSeconds, double range, double durationSeconds, int proficiency) {
        return new SpellValues(ofCommon(cooldownSeconds, range, durationSeconds), proficiency);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static int toTicks(double seconds) {
        return (int) Math.round(seconds * TICKS_PER_SECOND);
    }

    public static double toSeconds(int ticks) {
        return (double) ticks / TICKS_PER_SECOND;
    }

    public int cooldownTicks() {
        return toTicks(get(SpellStat.COOLDOWN));
    }

    public double range() {
        return get(SpellStat.RANGE);
    }

    public int durationTicks() {
        return toTicks(get(SpellStat.DURATION));
    }

    public double power() {
        return get(SpellStat.POWER);
    }

    public double radius() {
        return get(SpellStat.RADIUS);
    }

    /** The value of a stat, or zero when the spell does not declare it. */
    public double get(SpellStat stat) {
        return get(stat.id());
    }

    public double get(Identifier statId) {
        for (Map.Entry<SpellStat, Double> entry : stats.entrySet()) {
            if (entry.getKey().id().equals(statId)) {
                return entry.getValue();
            }
        }
        return 0.0;
    }

    public boolean declares(Identifier statId) {
        return stats.keySet().stream().anyMatch(stat -> stat.id().equals(statId));
    }

    /**
     * The values one cast uses. Talent modifiers apply first (additions, then multipliers), then
     * the caster's attributes, then the limits: no cooldown below {@link #MIN_COOLDOWN_SECONDS}
     * and nothing negative. Modifiers for stats this spell does not declare are ignored.
     */
    public SpellValues resolve(Collection<StatModifier> modifiers, AttributeFactors factors) {
        Map<SpellStat, Double> resolved = new LinkedHashMap<>();
        stats.forEach((stat, base) -> {
            double added = base;
            double multiplier = 1.0;
            for (StatModifier modifier : modifiers) {
                if (modifier.stat().equals(stat.id())) {
                    added += modifier.add();
                    multiplier += modifier.multiply();
                }
            }
            double value = added * Math.max(0.0, multiplier) * factors.multiplier(stat.scaling());
            double floor = stat.id().equals(SpellStat.COOLDOWN.id()) ? MIN_COOLDOWN_SECONDS : 0.0;
            resolved.put(stat, Math.max(floor, value));
        });
        return new SpellValues(resolved, proficiency);
    }

    private static Map<SpellStat, Double> ofCommon(double cooldownSeconds, double range, double durationSeconds) {
        Map<SpellStat, Double> stats = new LinkedHashMap<>();
        stats.put(SpellStat.COOLDOWN, cooldownSeconds);
        if (range > 0.0) {
            stats.put(SpellStat.RANGE, range);
        }
        if (durationSeconds > 0.0) {
            stats.put(SpellStat.DURATION, durationSeconds);
        }
        return stats;
    }

    public static final class Builder {
        private final Map<SpellStat, Double> stats = new LinkedHashMap<>();
        private int proficiency;

        private Builder() {
        }

        public Builder cooldown(double seconds) {
            return stat(SpellStat.COOLDOWN, seconds);
        }

        public Builder range(double blocks) {
            return stat(SpellStat.RANGE, blocks);
        }

        public Builder duration(double seconds) {
            return stat(SpellStat.DURATION, seconds);
        }

        public Builder radius(double blocks) {
            return stat(SpellStat.RADIUS, blocks);
        }

        /** Power that is neither damage nor healing, such as a block count. */
        public Builder power(double amount, SpellStat.Format format) {
            return stat(SpellStat.POWER.shownAs(format), amount);
        }

        /** Power that is damage or healing, and therefore grows with spell power. */
        public Builder scaledPower(double amount) {
            return stat(SpellStat.POWER.scaledBy(SpellStat.Scaling.SPELL_POWER), amount);
        }

        public Builder stat(SpellStat stat, double value) {
            stats.put(stat, value);
            return this;
        }

        public Builder proficiency(int amount) {
            proficiency = amount;
            return this;
        }

        public SpellValues build() {
            return new SpellValues(stats, proficiency);
        }
    }
}
