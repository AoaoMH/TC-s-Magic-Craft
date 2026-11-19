package tc.magiccraft.core.spell;

import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.core.cast.RayTargeting;

public non-sealed interface RaySpell extends Spell {
    enum Target {
        ENTITY,
        BLOCK,
        /**
         * The nearest unobstructed entity along the aim ray when there is one, otherwise the block
         * the ray hits. Entities go through {@link #tryApply}, blocks through {@link #applyBlock}
         * and a ray that hits neither through {@link #applyMiss}.
         */
        ENTITY_OR_BLOCK
    }

    @Override
    default CastForm form() {
        return CastForm.RAY;
    }

    default Target target() {
        return Target.ENTITY;
    }

    default ClipContext.Fluid fluidClip() {
        return ClipContext.Fluid.NONE;
    }

    default ClipContext.Fluid fluidClip(CastContext context) {
        return fluidClip();
    }

    /** How far from the line of sight, in blocks, an entity may be and still be targeted. */
    default double radius() {
        return 0.5;
    }

    /** When true, hits only the nearest unobstructed entity along the aim ray with instant beam visuals. */
    default boolean singleTarget() {
        return false;
    }

    /** When true for entity rays, hitting or affecting nothing fails with NO_TARGET and starts no cooldown. */
    default boolean requiresTarget() {
        return false;
    }

    /** Beam color as 0xRRGGBB when {@link #singleTarget()} emits a ray flash; 0 disables the beam. */
    default int beamColor() {
        return 0;
    }

    default boolean canTarget(Entity entity) {
        return false;
    }

    /** Context-aware target filter used when talents unlock new target types. */
    default boolean canTarget(CastContext context, Entity entity) {
        return canTarget(entity);
    }

    /** When true, entity search ignores solid blocks along the line of sight. */
    default boolean ignoreWalls(CastContext context) {
        return false;
    }

    /** Finds candidate entities for multi-target ray spells. */
    default List<Entity> findTargets(CastContext context, double range, double radius) {
        return RayTargeting.find(
                context.caster(),
                range,
                radius,
                !ignoreWalls(context),
                entity -> canTarget(context, entity));
    }

    /** Called once for every targeted entity that is within range and not behind a solid block. */
    default void apply(CastContext context, Entity target) {
    }

    /** Entity-application variant that can report whether {@code target} was actually acted upon. */
    default boolean tryApply(CastContext context, Entity target) {
        apply(context, target);
        return true;
    }

    /**
     * Applies the ray to one entity. A {@link SpellReactive} target gets to handle the spell itself
     * first; when it does, the spell's own effect is skipped and the cast still succeeds.
     */
    default boolean applyTo(CastContext context, Entity target) {
        if (target instanceof SpellReactive reactive && reactive.interceptSpell(context)) {
            return true;
        }
        return tryApply(context, target);
    }

    /** Applies the ray to all found entities; returns whether at least one entity was acted upon. */
    default boolean applyTargets(CastContext context, List<Entity> targets) {
        boolean anyApplied = false;
        for (Entity target : targets) {
            if ((!disruptive() || context.canDamage(target)) && applyTo(context, target)) {
                anyApplied = true;
            }
        }
        return anyApplied;
    }

    /** Fallback invoked when an entity ray with {@link #requiresTarget()} affects no entities. */
    default boolean applyFallback(CastContext context) {
        return false;
    }

    /**
     * Called when {@link #target()} is {@link Target#BLOCK} and the aim ray hits a block within range.
     *
     * @return false when there is no valid block to act on (cast fails with no cooldown)
     */
    default boolean applyBlock(CastContext context, BlockHitResult hit) {
        return false;
    }

    /** Called when {@link #target()} is {@link Target#BLOCK} and the aim ray hits nothing within range. */
    default boolean applyMiss(CastContext context) {
        return false;
    }

    /** Called when a single-target ray is reflected back onto the caster by a defender's ward. */
    default void onReflected(CastContext originalContext, LivingEntity defender, Vec3 hitPos) {
    }
}
