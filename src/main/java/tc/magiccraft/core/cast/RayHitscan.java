package tc.magiccraft.core.cast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
 * Instantaneous hitscan along the caster's eye ray, clipped by solid blocks and resolved against
 * entity bounding boxes.
 */
public final class RayHitscan {
    private RayHitscan() {
    }

    public record HitscanResult(Vec3 eye, Vec3 hitLocation, @Nullable Entity hitEntity) {
    }

    public record EntityHit(Entity entity, Vec3 point, double distanceSqr) {
    }

    public record MultiHitscanResult(Vec3 eye, Vec3 end, List<EntityHit> hits) {
    }

    public static HitscanResult trace(ServerPlayer caster, double range, double hitRadius, Predicate<Entity> filter) {
        return trace(caster, range, hitRadius, ClipContext.Fluid.NONE, filter);
    }

    public static HitscanResult trace(
            ServerPlayer caster,
            double range,
            double hitRadius,
            ClipContext.Fluid fluidClip,
            Predicate<Entity> filter) {
        MultiHitscanResult result = traceAll(caster, range, hitRadius, fluidClip, filter);
        if (result.hits().isEmpty()) {
            return new HitscanResult(result.eye(), result.end(), null);
        }
        EntityHit first = result.hits().getFirst();
        return new HitscanResult(result.eye(), first.point(), first.entity());
    }

    /** Traces all entities along the unobstructed ray, ordered nearest to farthest from the caster. */
    public static MultiHitscanResult traceAll(ServerPlayer caster, double range, double hitRadius, Predicate<Entity> filter) {
        return traceAll(caster, range, hitRadius, ClipContext.Fluid.NONE, filter);
    }

    public static MultiHitscanResult traceAll(
            ServerPlayer caster,
            double range,
            double hitRadius,
            ClipContext.Fluid fluidClip,
            Predicate<Entity> filter) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 maxEnd = eye.add(look.scale(range));

        HitResult blockHit = caster.level().clipIncludingBorder(
                new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, fluidClip, caster));
        Vec3 end = blockHit.getType() == HitResult.Type.MISS ? maxEnd : blockHit.getLocation();

        double endDistSqr = eye.distanceToSqr(end);
        List<EntityHit> hits = new ArrayList<>();
        for (Entity entity : caster.level().getEntities(caster, new AABB(eye, end).inflate(hitRadius + 1.0),
                candidate -> candidate.isAlive() && !candidate.isSpectator() && candidate != caster && filter.test(candidate))) {
            AABB box = entity.getBoundingBox().inflate(hitRadius);
            Optional<Vec3> hit = box.contains(eye) ? Optional.of(eye) : box.clip(eye, end);
            if (hit.isPresent()) {
                double distSqr = eye.distanceToSqr(hit.get());
                if (distSqr < endDistSqr) {
                    hits.add(new EntityHit(entity, hit.get(), distSqr));
                }
            }
        }
        hits.sort(Comparator.comparingDouble(EntityHit::distanceSqr));
        return new MultiHitscanResult(eye, end, List.copyOf(hits));
    }
}
