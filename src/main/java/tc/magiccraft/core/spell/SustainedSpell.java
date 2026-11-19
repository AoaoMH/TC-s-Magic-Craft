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

    enum EndReason {
        MANUAL,
        EXPIRED,
        INTERRUPTED
    }

    interface Effect {
        /** Called right after the session becomes active; return false to end it immediately. */
        default boolean onStarted() {
            return true;
        }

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

        /** Called when ending with context on whether the caster ended it manually or it timed out. */
        default void end(EndReason reason) {
            end();
        }

        /** Whether this effect expires automatically after its resolved duration. */
        default boolean expiresWithDuration() {
            return true;
        }

        /** Whether the caster's wand tip glows while this effect runs. */
        default boolean lightsWand() {
            return false;
        }
    }
}
