package tc.magiccraft.core.spell;

public enum CastForm {
    /** Stays on until cast again. Cooldown starts when it ends. */
    TOGGLE,
    /** Active only while the use key is held. Cooldown starts when it ends. */
    CHANNEL,
    /** Launches a flying bolt that affects the first entity it hits. */
    PROJECTILE,
    /** Affects the caster immediately. */
    SELF,
    /** Immediately affects targets along the caster's line of sight. */
    RAY;

    public boolean isSustained() {
        return this == TOGGLE || this == CHANNEL;
    }
}
