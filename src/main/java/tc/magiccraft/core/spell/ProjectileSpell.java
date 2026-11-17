package tc.magiccraft.core.spell;

import net.minecraft.world.entity.Entity;

public non-sealed interface ProjectileSpell extends Spell {
    @Override
    default CastForm form() {
        return CastForm.PROJECTILE;
    }

    /** Called on the server for the first entity the bolt hits, never for the caster. */
    void onHit(CastContext context, Entity target);

    /** Colour of the trail the bolt leaves behind, as 0xRRGGBB. */
    default int trailColor() {
        return 0xFFFFFF;
    }

    /** Travel speed in blocks per server tick. */
    default double speed() {
        return 1.5;
    }
}
