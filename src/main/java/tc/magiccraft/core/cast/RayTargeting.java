package tc.magiccraft.core.cast;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class RayTargeting {
    private RayTargeting() {
    }

    /**
     * Finds entities along the caster's line of sight: within {@code range} blocks ahead, no more
     * than {@code radius} blocks off the line, and not hidden behind a solid block. Nearest first.
     */
    public static List<Entity> find(ServerPlayer caster, double range, double radius, Predicate<Entity> filter) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        AABB searchBox = new AABB(eye, eye.add(look.scale(range))).inflate(radius + 1.0);
        return caster.level().getEntities(caster, searchBox, entity -> entity.isAlive() && filter.test(entity)).stream()
                .filter(entity -> {
                    Vec3 center = entity.getBoundingBox().getCenter();
                    double along = center.subtract(eye).dot(look);
                    if (along < 0 || along > range) {
                        return false;
                    }
                    double offLine = center.distanceTo(eye.add(look.scale(along)));
                    return offLine <= radius && isVisible(caster, eye, center);
                })
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(eye)))
                .toList();
    }

    private static boolean isVisible(ServerPlayer caster, Vec3 from, Vec3 to) {
        ClipContext clip = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster);
        return caster.level().clip(clip).getType() == HitResult.Type.MISS;
    }
}
