package tc.magiccraft.core.spell;

public non-sealed interface SelfSpell extends Spell {
    @Override
    default CastForm form() {
        return CastForm.SELF;
    }

    /**
     * Applies the spell effect to the caster or surroundings.
     *
     * @return false when there is no valid target to act on (cast fails with no cooldown)
     */
    boolean apply(CastContext context);
}
