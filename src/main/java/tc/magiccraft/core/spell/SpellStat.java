package tc.magiccraft.core.spell;

import net.minecraft.resources.Identifier;
import tc.magiccraft.TcMagic;

/**
 * One tunable number of a spell. Two stats with the same id are the same number; a spell picks
 * how its own copy is scaled and shown, so that power can be damage for one spell and a block
 * count for another.
 *
 * @param id      identifies the stat in config files and talent definitions
 * @param scaling the magic attribute that modifies this stat
 * @param format  how the value is shown to players
 */
public record SpellStat(Identifier id, Scaling scaling, Format format) {
    public static final SpellStat COOLDOWN = new SpellStat(TcMagic.id("cooldown"), Scaling.COOLDOWN_REDUCTION, Format.SECONDS);
    public static final SpellStat RANGE = new SpellStat(TcMagic.id("range"), Scaling.CAST_RANGE, Format.BLOCKS);
    public static final SpellStat DURATION = new SpellStat(TcMagic.id("duration"), Scaling.EFFECT_DURATION, Format.SECONDS);
    /** Unscaled by default. Spells whose power is damage or healing declare it scaled by spell power. */
    public static final SpellStat POWER = new SpellStat(TcMagic.id("power"), Scaling.NONE, Format.NUMBER);
    public static final SpellStat RADIUS = new SpellStat(TcMagic.id("radius"), Scaling.EFFECT_AREA, Format.BLOCKS);
    public static final SpellStat PROJECTILE_SPEED = new SpellStat(TcMagic.id("projectile_speed"), Scaling.NONE, Format.NUMBER);
    public static final SpellStat DRAG_SPEED = new SpellStat(TcMagic.id("drag_speed"), Scaling.NONE, Format.NUMBER);
    public static final SpellStat HIT_RADIUS = new SpellStat(TcMagic.id("hit_radius"), Scaling.NONE, Format.BLOCKS);
    public static final SpellStat BOUNCES = new SpellStat(TcMagic.id("bounces"), Scaling.NONE, Format.COUNT);
    public static final SpellStat BOUNCE_DECAY = new SpellStat(TcMagic.id("bounce_decay"), Scaling.NONE, Format.PERCENT);
    public static final SpellStat FIRE_INTERVAL = new SpellStat(TcMagic.id("fire_interval"), Scaling.NONE, Format.SECONDS);
    public static final SpellStat HEAL_RATIO = new SpellStat(TcMagic.id("heal_ratio"), Scaling.NONE, Format.PERCENT);
    public static final SpellStat DIG_SPEED = new SpellStat(TcMagic.id("dig_speed"), Scaling.NONE, Format.PERCENT);
    public static final SpellStat IMPACT_DAMAGE = new SpellStat(TcMagic.id("impact_damage"), Scaling.SPELL_POWER, Format.NUMBER);
    public static final SpellStat WET_RADIUS = new SpellStat(TcMagic.id("wet_radius"), Scaling.EFFECT_AREA, Format.BLOCKS);
    public static final SpellStat MIN_REPAIR = new SpellStat(TcMagic.id("min_repair"), Scaling.NONE, Format.NUMBER);
    public static final SpellStat PULSE_INTERVAL = new SpellStat(TcMagic.id("pulse_interval"), Scaling.NONE, Format.SECONDS);

    public enum Scaling {
        NONE,
        SPELL_POWER,
        COOLDOWN_REDUCTION,
        CAST_RANGE,
        EFFECT_DURATION,
        EFFECT_AREA
    }

    public enum Format {
        SECONDS,
        BLOCKS,
        NUMBER,
        PERCENT,
        COUNT
    }

    public SpellStat scaledBy(Scaling newScaling) {
        return new SpellStat(id, newScaling, format);
    }

    public SpellStat shownAs(Format newFormat) {
        return new SpellStat(id, scaling, newFormat);
    }

    public String translationKey() {
        return "spell_stat." + id.getNamespace() + "." + id.getPath();
    }
}
