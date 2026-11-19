package tc.magiccraft.core.cast;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class RayTargeting {
    public static final double ITEM_GRAVITY = 0.04;
    public static final double ORB_GRAVITY = 0.03;
    public static final double AIR_DRAG = 0.98;

    private RayTargeting() {
    }

    /**
     * Finds entities along the caster's line of sight: within {@code range} blocks ahead, no more
     * than {@code radius} blocks off the line, and not hidden behind a solid block. Nearest first.
     */
    public static List<Entity> find(ServerPlayer caster, double range, double radius, Predicate<Entity> filter) {
        return find(caster, range, radius, true, filter);
    }

    /**
     * Finds entities along the caster's line of sight, optionally ignoring intervening blocks.
     */
    public static List<Entity> find(
            ServerPlayer caster,
            double range,
            double radius,
            boolean requireLineOfSight,
            Predicate<Entity> filter) {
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
                    return offLine <= radius && (!requireLineOfSight || isVisible(caster, eye, center));
                })
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(eye)))
                .toList();
    }

    private static boolean isVisible(ServerPlayer caster, Vec3 from, Vec3 to) {
        ClipContext clip = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster);
        return caster.level().clip(clip).getType() == HitResult.Type.MISS;
    }

    /**
     * Computes initial launch velocity that carries an entity under constant gravity and drag
     * across {@code offset} in {@code ticks} server ticks.
     */
    public static Vec3 launchVelocity(Vec3 offset, int ticks, double gravity, double drag) {
        double travelPerSpeed = (1.0 - Math.pow(drag, ticks)) / (1.0 - drag);
        double fallen = gravity / (1.0 - drag) * (ticks - drag * travelPerSpeed);
        return new Vec3(
                offset.x / travelPerSpeed,
                (offset.y + fallen) / travelPerSpeed,
                offset.z / travelPerSpeed);
    }

    /** Launches {@code entity} along a ballistic arc toward {@code destination}. */
    public static void pullToward(
            Entity entity,
            Vec3 destination,
            double blocksPerTick,
            int minTicks,
            int maxTicks,
            double gravity,
            double drag) {
        Vec3 offset = destination.subtract(entity.position());
        int ticks = Mth.clamp(Mth.ceil(offset.length() / Math.max(0.1, blocksPerTick)), minTicks, maxTicks);
        entity.setDeltaMovement(launchVelocity(offset, ticks, gravity, drag));
        entity.hurtMarked = true;
    }
}
