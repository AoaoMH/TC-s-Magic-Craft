package tc.magiccraft.core.spell;

import net.minecraft.world.entity.Entity;

public non-sealed interface RaySpell extends Spell {
    @Override
    default CastForm form() {
        return CastForm.RAY;
    }

    /** How far from the line of sight, in blocks, an entity may be and still be targeted. */
    default double radius() {
        return 0.5;
    }

    /** When true, hits only the nearest unobstructed entity along the aim ray with instant beam visuals. */
    default boolean singleTarget() {
        return false;
    }

    /** Beam color as 0xRRGGBB when {@link #singleTarget()} emits a ray flash; 0 disables the beam. */
    default int beamColor() {
        return 0;
    }

    boolean canTarget(Entity entity);

    /** Called once for every targeted entity that is within range and not behind a solid block. */
    void apply(CastContext context, Entity target);
}
