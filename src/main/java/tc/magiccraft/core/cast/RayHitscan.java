package tc.magiccraft.core.cast;

import java.util.Optional;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Single-target instantaneous hitscan along the caster's eye ray, clipped by solid blocks and
 * resolved against the nearest unobstructed entity bounding box.
 */
public final class RayHitscan {
    private RayHitscan() {
    }

    public record HitscanResult(Vec3 eye, Vec3 hitLocation, @Nullable Entity hitEntity) {
    }

    public static HitscanResult trace(ServerPlayer caster, double range, double hitRadius, Predicate<Entity> filter) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 maxEnd = eye.add(look.scale(range));

        HitResult blockHit = caster.level().clipIncludingBorder(
                new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 end = blockHit.getType() == HitResult.Type.MISS ? maxEnd : blockHit.getLocation();

        Entity nearestEntity = null;
        Vec3 nearestPoint = end;
        double nearestDistSqr = eye.distanceToSqr(end);

        for (Entity entity : caster.level().getEntities(caster, new AABB(eye, end).inflate(hitRadius + 1.0),
                candidate -> candidate.isAlive() && !candidate.isSpectator() && candidate != caster && filter.test(candidate))) {
            AABB box = entity.getBoundingBox().inflate(hitRadius);
            Optional<Vec3> hit = box.contains(eye) ? Optional.of(eye) : box.clip(eye, end);
            if (hit.isPresent()) {
                double distSqr = eye.distanceToSqr(hit.get());
                if (distSqr < nearestDistSqr) {
                    nearestDistSqr = distSqr;
                    nearestEntity = entity;
                    nearestPoint = hit.get();
                }
            }
        }
        return new HitscanResult(eye, nearestPoint, nearestEntity);
    }
}
