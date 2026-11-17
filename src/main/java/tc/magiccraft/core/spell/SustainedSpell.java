package tc.magiccraft.core.spell;

import java.util.Optional;

/**
 * A spell whose effect lasts over time: {@link CastForm#TOGGLE} or {@link CastForm#CHANNEL}.
 */
public non-sealed interface SustainedSpell extends Spell {
    /**
     * Whether the spell requires the caster to keep holding a wand in the main hand while active.
     * Defaults to {@code true}; spells like Lumos override this to remain active when stowed.
     */
    default boolean requiresHeldWand() {
        return true;
    }

    /**
     * Starts the effect.
     *
     * @return the running effect, or empty when there is nothing to act on (the cast then fails
     *         without starting a cooldown)
     */
    Optional<Effect> begin(CastContext context);

    interface Effect {
        /**
         * Called every server tick while the effect runs.
         *
         * @return false to end the effect, for example because its target is gone
         */
        default boolean tick() {
            return true;
        }

        /** Called exactly once when the effect ends, for any reason. */
        void end();

        /** Whether the caster's wand tip glows while this effect runs. */
        default boolean lightsWand() {
            return false;
        }
    }
}
