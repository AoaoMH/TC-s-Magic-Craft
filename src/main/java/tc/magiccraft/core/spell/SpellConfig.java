package tc.magiccraft.core.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import net.minecraft.resources.Identifier;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;
import tc.magiccraft.core.item.WandBasicAttack;

/**
 * Server config holding the tunable numbers of every spell that was {@link #define defined}: one
 * entry per stat the spell declares, plus its proficiency. Spells without an entry, and all
 * spells while the config is not loaded, use their defaults.
 */
public final class SpellConfig {
    /**
     * Revision of the built-in spell and basic-attack numbers. Raise it whenever defaults change in a
     * way existing config files must pick up; files stamped with a lower revision are reset once.
     */
    public static final int DEFAULTS_REVISION = 2;
    public static final int LEGACY_DEFAULTS_REVISION = 1;
    public static final double DEFAULT_WEAKNESS_MULTIPLIER = 1.5;
    public static final double DEFAULT_RESISTANCE_MULTIPLIER = 0.5;
    public static final int DEFAULT_MAX_BONUS_TALENT_POINTS = 10;
    public static final int DEFAULT_RESET_XP_LEVELS = 3;
    public static final int DEFAULT_ORE_SENSE_MAX_RADIUS = 32;
    private static final double MAX_SECONDS = 3600.0;
    private static final double MAX_BLOCKS = 128.0;
    private static final double MAX_OTHER = 100000.0;

    private final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
    private final Map<Identifier, Entry> entries = new HashMap<>();
    private final Map<Identifier, BasicAttackEntry> basicAttackEntries = new HashMap<>();
    private final List<ModConfigSpec.ConfigValue<?>> revisioned = new ArrayList<>();
    private final ModConfigSpec.IntValue defaultsRevision;
    private final ModConfigSpec.IntValue resetXpLevels;
    private final ModConfigSpec.IntValue maxBonusTalentPoints;
    private final ModConfigSpec.IntValue oreSenseMaxRadius;
    private final ModConfigSpec.DoubleValue weaknessMultiplier;
    private final ModConfigSpec.DoubleValue resistanceMultiplier;
    private ModConfigSpec spec;

    /** What {@link #applyDefaultsRevision()} did to the loaded file. */
    public enum RevisionUpdate {
        /** The file already carries the current revision. */
        CURRENT,
        /** The file was older but held no customised number; only the revision was written. */
        STAMPED,
        /** The file was older and at least one spell or basic-attack number was put back to its default. */
        RESET
    }

    public SpellConfig() {
        defaultsRevision = builder.comment(
                        "Revision of the built-in spell numbers this file was written for. Managed by the mod:",
                        "when it is lower than the mod's own revision, every value under [spells] and [basic_attacks]",
                        "is reset to its default once and this number is updated.")
                .defineInRange("defaults_revision", LEGACY_DEFAULTS_REVISION, LEGACY_DEFAULTS_REVISION, Integer.MAX_VALUE);
        builder.push("talents");
        resetXpLevels = builder.comment("Experience levels consumed when resetting one spell's talents in survival mode.")
                .defineInRange("reset_xp_levels", DEFAULT_RESET_XP_LEVELS, 0, 1000);
        maxBonusTalentPoints = builder.comment("Most bonus talent points one player can hold on top of their magic level.")
                .defineInRange("max_bonus_points", DEFAULT_MAX_BONUS_TALENT_POINTS, 0, 100);
        builder.pop();
        builder.push("elements");
        weaknessMultiplier = builder.comment("Damage multiplier when a hit carries an element its target is weak to.")
                .defineInRange("weakness_multiplier", DEFAULT_WEAKNESS_MULTIPLIER, 1.0, 10.0);
        resistanceMultiplier = builder.comment("Damage multiplier when a hit carries an element its target resists.")
                .defineInRange("resistance_multiplier", DEFAULT_RESISTANCE_MULTIPLIER, 0.0, 1.0);
        builder.pop();
        builder.push("limits");
        oreSenseMaxRadius = builder.comment("Maximum block scan radius for Ore Sense after talents and attributes.")
                .defineInRange("ore_sense_max_radius", DEFAULT_ORE_SENSE_MAX_RADIUS, 1, 64);
        builder.pop();
        defineBasicAttack(WandBasicAttack.DEFAULT_ID, WandBasicAttack.DEFAULT);
    }

    public void define(Identifier id, SpellValues defaults) {
        if (spec != null) {
            throw new IllegalStateException("Spell config is already built; define " + id + " earlier");
        }
        List<String> path = List.of("spells", id.getNamespace(), id.getPath());
        builder.push(path);
        Map<SpellStat, ModConfigSpec.DoubleValue> stats = new LinkedHashMap<>();
        defaults.stats().forEach((stat, value) -> stats.put(stat, builder.comment(comment(stat))
                .defineInRange(key(stat), value, 0.0, max(stat))));
        ModConfigSpec.IntValue proficiency = builder.comment("Proficiency granted per successful cast.")
                .defineInRange("proficiency", defaults.proficiency(), 0, 100000);
        entries.put(id, new Entry(stats, proficiency));
        revisioned.addAll(stats.values());
        revisioned.add(proficiency);
        builder.pop(path.size());
    }

    /** Defines server-configurable base parameters for a wand core's basic attack. */
    public void defineBasicAttack(Identifier coreId, WandBasicAttack defaults) {
        if (spec != null) {
            throw new IllegalStateException("Spell config is already built; define basic attack " + coreId + " earlier");
        }
        List<String> path = List.of("basic_attacks", coreId.getNamespace(), coreId.getPath());
        builder.push(path);
        BasicAttackEntry entry = new BasicAttackEntry(
                builder.comment("Base damage before Spell Power and critical multiplier.").defineInRange("damage", defaults.damage(), 0.0, 1000.0),
                builder.comment("Cooldown interval between shots in ticks.").defineInRange("cooldown_ticks", defaults.cooldownTicks(), 1, 1200),
                builder.comment("Maximum ray reach in blocks.").defineInRange("range", defaults.range(), 1.0, MAX_BLOCKS),
                builder.comment("Horizontal knockback impulse.").defineInRange("knockback", defaults.knockback(), 0.0, 10.0),
                builder.comment("Ignite or Slowness II duration in ticks.").defineInRange("effect_duration_ticks", defaults.effectDurationTicks(), 0, 1200),
                builder.comment("Maximum entities hit for piercing cores.").defineInRange("max_targets", defaults.maxTargets(), 1, 32),
                builder.comment("Search radius in blocks for chaining cores.").defineInRange("chain_range", defaults.chainRange(), 0.0, 32.0),
                builder.comment("Fraction of damage dealt to the chained target.").defineInRange("chain_damage_ratio", defaults.chainDamageRatio(), 0.0, 5.0));
        basicAttackEntries.put(coreId, entry);
        revisioned.addAll(List.of(entry.damage, entry.cooldownTicks, entry.range, entry.knockback,
                entry.effectDurationTicks, entry.maxTargets, entry.chainRange, entry.chainDamageRatio));
        builder.pop(path.size());
    }

    /** Adds a custom top-level section to the server config before {@link #build()}. */
    public void defineSection(String sectionName, Consumer<ModConfigSpec.Builder> consumer) {
        if (spec != null) {
            throw new IllegalStateException("Spell config is already built; define section " + sectionName + " earlier");
        }
        builder.push(sectionName);
        consumer.accept(builder);
        builder.pop();
    }

    /** The config key of a stat: its id path, with {@code _seconds} appended for time stats. */
    public static String key(SpellStat stat) {
        return stat.format() == SpellStat.Format.SECONDS ? stat.id().getPath() + "_seconds" : stat.id().getPath();
    }

    public ModConfigSpec build() {
        spec = builder.build();
        return spec;
    }

    /** Whether {@code candidate} is the spec built by this config. */
    public boolean owns(IConfigSpec candidate) {
        return spec != null && spec == candidate;
    }

    /**
     * Brings a loaded file written for older defaults up to {@link #DEFAULTS_REVISION}: every spell
     * and basic-attack number goes back to its default, the revision is stamped and the file saved.
     * Does nothing while unloaded or when the file is already current.
     */
    public RevisionUpdate applyDefaultsRevision() {
        if (spec == null || !spec.isLoaded() || defaultsRevision.get() >= DEFAULTS_REVISION) {
            return RevisionUpdate.CURRENT;
        }
        boolean changed = false;
        for (ModConfigSpec.ConfigValue<?> value : revisioned) {
            changed |= resetToDefault(value);
        }
        defaultsRevision.set(DEFAULTS_REVISION);
        spec.save();
        return changed ? RevisionUpdate.RESET : RevisionUpdate.STAMPED;
    }

    private static <T> boolean resetToDefault(ModConfigSpec.ConfigValue<T> value) {
        T fallback = value.getDefault();
        if (Objects.equals(value.get(), fallback)) {
            return false;
        }
        value.set(fallback);
        return true;
    }

    public SpellValues values(Identifier id, Spell spell) {
        Entry entry = entries.get(id);
        if (entry == null || spec == null || !spec.isLoaded()) {
            return spell.defaults();
        }
        Map<SpellStat, Double> stats = new LinkedHashMap<>();
        entry.stats.forEach((stat, value) -> stats.put(stat, value.get()));
        return new SpellValues(stats, entry.proficiency.get());
    }

    /** Resolved basic attack parameters for {@code coreId}, falling back to {@code defaults} while unloaded. */
    public WandBasicAttack basicAttack(Identifier coreId, WandBasicAttack defaults) {
        BasicAttackEntry entry = basicAttackEntries.get(coreId);
        if (entry == null || spec == null || !spec.isLoaded()) {
            return defaults;
        }
        return defaults.withNumbers(
                entry.range.get(),
                entry.damage.get().floatValue(),
                entry.knockback.get(),
                entry.cooldownTicks.get(),
                entry.effectDurationTicks.get(),
                entry.maxTargets.get(),
                entry.chainRange.get(),
                entry.chainDamageRatio.get());
    }

    public int resetXpLevels() {
        return spec != null && spec.isLoaded() ? resetXpLevels.get() : DEFAULT_RESET_XP_LEVELS;
    }

    public int maxBonusTalentPoints() {
        return spec != null && spec.isLoaded() ? maxBonusTalentPoints.get() : DEFAULT_MAX_BONUS_TALENT_POINTS;
    }

    public double weaknessMultiplier() {
        return spec != null && spec.isLoaded() ? weaknessMultiplier.get() : DEFAULT_WEAKNESS_MULTIPLIER;
    }

    public double resistanceMultiplier() {
        return spec != null && spec.isLoaded() ? resistanceMultiplier.get() : DEFAULT_RESISTANCE_MULTIPLIER;
    }

    public int oreSenseMaxRadius() {
        return spec != null && spec.isLoaded() ? oreSenseMaxRadius.get() : DEFAULT_ORE_SENSE_MAX_RADIUS;
    }

    public Entry entry(Identifier id) {
        return entries.get(id);
    }

    private static String comment(SpellStat stat) {
        if (stat.id().equals(SpellStat.COOLDOWN.id())) {
            return "Cooldown in seconds. Talents and attributes never shorten it below " + SpellValues.MIN_COOLDOWN_SECONDS + ".";
        }
        if (stat.id().equals(SpellStat.RANGE.id())) {
            return "Cast distance in blocks.";
        }
        if (stat.id().equals(SpellStat.DURATION.id())) {
            return "Effect duration, or the longest channel time, in seconds.";
        }
        if (stat.id().equals(SpellStat.POWER.id())) {
            return "Power: what it measures depends on the spell, see docs/spells.md.";
        }
        if (stat.id().equals(SpellStat.RADIUS.id())) {
            return "Radius of the affected area in blocks.";
        }
        return "Base value of " + stat.id() + ".";
    }

    private static double max(SpellStat stat) {
        return switch (stat.format()) {
            case SECONDS -> MAX_SECONDS;
            case BLOCKS -> MAX_BLOCKS;
            case NUMBER, PERCENT, COUNT -> MAX_OTHER;
        };
    }

    public record Entry(Map<SpellStat, ModConfigSpec.DoubleValue> stats, ModConfigSpec.IntValue proficiency) {
    }

    public record BasicAttackEntry(
            ModConfigSpec.DoubleValue damage,
            ModConfigSpec.IntValue cooldownTicks,
            ModConfigSpec.DoubleValue range,
            ModConfigSpec.DoubleValue knockback,
            ModConfigSpec.IntValue effectDurationTicks,
            ModConfigSpec.IntValue maxTargets,
            ModConfigSpec.DoubleValue chainRange,
            ModConfigSpec.DoubleValue chainDamageRatio) {
    }
}
