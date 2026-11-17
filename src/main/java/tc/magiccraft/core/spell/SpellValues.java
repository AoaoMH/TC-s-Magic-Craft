package tc.magiccraft.core.spell;

/**
 * The tunable numbers of a spell. Not every spell uses every value; unused ones are zero.
 *
 * @param cooldownTicks cooldown length
 * @param range         cast distance in blocks
 * @param durationTicks effect duration, or the longest channel time
 * @param proficiency   proficiency granted per successful cast
 */
public record SpellValues(int cooldownTicks, double range, int durationTicks, int proficiency) {
    public static final int TICKS_PER_SECOND = 20;

    public static SpellValues ofSeconds(double cooldownSeconds, double range, double durationSeconds, int proficiency) {
        return new SpellValues(toTicks(cooldownSeconds), range, toTicks(durationSeconds), proficiency);
    }

    public static int toTicks(double seconds) {
        return (int) Math.round(seconds * TICKS_PER_SECOND);
    }

    public static double toSeconds(int ticks) {
        return (double) ticks / TICKS_PER_SECOND;
    }
}
