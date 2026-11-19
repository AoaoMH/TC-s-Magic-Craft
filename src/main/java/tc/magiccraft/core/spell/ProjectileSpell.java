package tc.magiccraft.core.spell;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.entity.SpellBolt;

public non-sealed interface ProjectileSpell extends Spell {
    @Override
    default CastForm form() {
        return CastForm.PROJECTILE;
    }

    /** Launches projectile(s) for this cast. Defaults to a single bolt along the caster's aim. */
    default void launch(CastContext context) {
        SpellBolt.launch(context);
    }

    /** Called on the server for the first entity the bolt hits, never for the caster. */
    void onHit(CastContext context, Entity target);

    /** Called when the bolt hits a block instead of an entity. */
    default void onHitBlock(CastContext context, Vec3 hitPos) {
    }

    /** Block-hit callback carrying block position and face direction. */
    default void onHitBlock(CastContext context, BlockHitResult hit) {
        onHitBlock(context, hit.getLocation());
    }

    /** Called once per server tick as the bolt traverses from {@code from} to {@code to}. */
    default void onFlightTick(CastContext context, Vec3 from, Vec3 to) {
    }

    /** Maximum number of distinct entities one bolt can hit before vanishing. */
    default int maxHits(CastContext context) {
        return 1;
    }

    /** Colour of the trail the bolt leaves behind, as 0xRRGGBB. */
    default int trailColor() {
        return 0xFFFFFF;
    }

    /** Travel speed in blocks per server tick. */
    default double speed() {
        return 1.5;
    }
}
