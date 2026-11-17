package tc.magiccraft.core.spell;

/**
 * A registered spell. Implement one of the form interfaces rather than this one directly.
 */
public sealed interface Spell permits SustainedSpell, ProjectileSpell, SelfSpell, RaySpell {
    CastForm form();

    /** Values used unless the server config overrides them. */
    SpellValues defaults();

    /**
     * Disruptive spells move, control or disarm their target. They never affect other players
     * while PvP is off, and never affect entities tagged as immune.
     */
    default boolean disruptive() {
        return false;
    }
}
