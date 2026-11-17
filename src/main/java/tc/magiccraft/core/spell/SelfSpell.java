package tc.magiccraft.core.spell;

public non-sealed interface SelfSpell extends Spell {
    @Override
    default CastForm form() {
        return CastForm.SELF;
    }

    void apply(CastContext context);
}
